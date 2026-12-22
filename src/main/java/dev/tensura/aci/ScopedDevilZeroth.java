package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSlayerArtsMagicConfig;
import com.github.hvnbael.trnightmare.feature.dragonslayer.ArcaneSlayerElement;
import dev.tensura.aci.mixin.ScopedDevilZerothQueues;
import dev.tensura.aci.mixin.ScopedDevilZerothDefenseAccess;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import io.github.manasmods.tensura.storage.TensuraStorages;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/** Exact native Ice Devil queue bodies, not spawned arrows or a recreated attack. */
public enum ScopedDevilZeroth implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private static final String BOW="zeroth_destruction_bow", BURST="ice_devil_zeroth_destruction",
        WALL="zeroth_ice_wall", SWORD="zeroth_long_sword";
    private enum Row {
        BOW(ArcaneSpell.ZEROTH_DESTRUCTION_BOW,20,18000,14,48,280,40,16,256),
        BURST(ArcaneSpell.ICE_DEVIL_ZEROTH_DESTRUCTION,30,80000,60,32,800,60,15,4096),
        WALL(ArcaneSpell.ZEROTH_ICE_WALL,1,10000,16,5.5,0,0,120,0),
        SWORD(ArcaneSpell.ZEROTH_LONG_SWORD,1,1500,20,4.5,0,0,300,0);
        final ArcaneSpell spell;final int cast,cd,freeze,life;final long bit;
        final double cost,range;
        final float damage;
        Row(ArcaneSpell spell,int cast,double cost,int cd,double range,float damage,int freeze,int life,long bit) {
            this.spell=spell;this.bit=bit;this.cast=cast;this.cost=cost;this.cd=cd;this.range=range;
            this.damage=damage;this.freeze=freeze;this.life=life;
        }
        boolean defense(){return this==WALL||this==SWORD;}
    }
    public interface Body {
        ServerLevel aci$level();
        SlayerArts.Striker aci$striker();
        boolean aci$bow();
        Vec3 aci$point();
        default Vec3 aci$dir(){return Vec3.ZERO;}
        default long aci$at(){return -1;}
        default double aci$traveled(){return 0;}
        default boolean aci$emptyPierced(){return false;}
    }
    private static final double SPEED=3, BOW_RADIUS=.8, BURST_RADIUS=9;
    private static final double MIN_DISTANCE_SQR=64, MAX_DISTANCE_SQR=900;
    private static final int PLAYER_GUARD=64;
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Object,Lease> MARKED=new IdentityHashMap<>();
    private static final Set<Mob> PAYMENT_MISMATCH=Collections.newSetFromMap(new WeakHashMap<>());
    private static final class Declined extends RuntimeException {
        Declined(){super(null,null,false,false);}
    }
    private static final class Frame {
        final Mob actor,foe; final ServerLevel world; final ManasSkillInstance skill;
        final Row row; final int key; final Vec3 center,dir,origin;
        boolean dispatch,entered,paying,charged,committed,revoked;
        SlayerArts.Striker striker; Object body; List<?> queue;ScopedDevilZerothDefenses.Lease defensive;
        Frame(Mob a,Mob t,ManasSkillInstance i,Row r,int key){
            actor=a;foe=t;world=(ServerLevel)a.level();skill=i;row=r;this.key=key;
            center=t.position();dir=a.getLookAngle().normalize();origin=a.getEyePosition().add(dir).add(0,-.1,0);
        }
    }
    private static final class Lease {
        final Frame f; final Body body; final long born;
        boolean attempted,success,frozen,pushed;
        Lease(Frame f,Body b){this.f=f;body=b;born=f.world.getGameTime();}
    }
    public static Set<String> ids(){return Set.of(BOW,BURST,WALL,SWORD);}
    private static boolean enabled(Row r){
        return r!=null&&Settings.enabled&&Settings.verifiedDefaults&&(r.defense()?Settings.scopedDevilZerothDefenses:Settings.scopedDevilZeroth)
            &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();
    }
    private static Row exact(ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!i.getSkillId().getNamespace().equals("trnightmare")
            ||i.getModes()!=1||!i.getSkill().getClass().getName().equals(TYPE))return null;
        return switch(i.getSkillId().getPath()){
            case BOW->Row.BOW;case BURST->Row.BURST;case WALL->Row.WALL;case SWORD->Row.SWORD;default->null;
        };
    }
    static ScopedDevilZeroth adapter(ManasSkillInstance i){return enabled(exact(i))?INPUT:null;}
    static boolean chargeId(ManasSkillInstance i){return adapter(i)!=null;}
    static int chargeTicks(ManasSkillInstance i){var r=exact(i);return r==null?-1:r.cast;}
    static long chargeBit(ManasSkillInstance i){var r=exact(i);return r==null?Long.MIN_VALUE:r.bit;}
    static boolean nativeChargeMatches(ManasSkillInstance i){
        return i.getSkill() instanceof ScopedDevilZerothDefenseAccess.Chant c&&c.aci$nativeChargeBit()==chargeBit(i);
    }
    static double fee(ManasSkillInstance i){var r=exact(i);return r==null?Double.NaN:r.cost;}
    static boolean chargeAuthority(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=shape(a,i);return r!=null&&live(a,t,i,r)&&(r.defense()
            ?ScopedDevilZerothDefenses.pre(a,(Mob)t,r==Row.WALL):unfrozen(t));
    }
    private static Row shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var m=(ArcaneSlayerSpellMagic)i.getSkill();var c=NightmareSlayerArtsMagicConfig.get();
            var r=exact(i);var expected=r.spell;
            if(!nativeChargeMatches(i)||m.spell()!=expected||m.element()!=ArcaneSlayerElement.ICE_DEVIL||!i.getSkillId().equals(expected.location())
                ||m.getMagiculeCost(a,i,0)!=r.cost||m.getAuraCost(a,i,0)!=0||m.getCastingTime(i,a)!=r.cast
                ||!SchoolSlayerArts.canStart(a,expected))return null;
            if(r==Row.WALL){
                var x=c.IceWall;
                return m.getDefaultCastTime()==0&&x.magiculeCost==r.cost&&x.cooldown==r.cd&&x.durationTicks==r.life
                    &&x.distance==2.5&&x.width==6&&x.height==4?r:null;
            }
            if(r==Row.SWORD){
                var x=c.LongSword;
                return m.getDefaultCastTime()==0&&x.magiculeCost==r.cost&&x.cooldown==r.cd&&x.durationSeconds*20==r.life
                    &&x.reachBonus==2&&x.iceShare==.4?r:null;
            }
            if(r==Row.BOW){
                var s=c.DestructionBow;
                return s.castTicks==r.cast&&s.magiculeCost==r.cost&&s.cooldown==r.cd&&s.range==r.range
                    &&s.speed==SPEED&&s.hitRadius==BOW_RADIUS&&s.damage==r.damage&&s.freezeTicks==r.freeze?r:null;
            }
            var s=c.ZerothDestruction;
            return s.castTicks==r.cast&&s.magiculeCost==r.cost&&s.cooldown==r.cd&&s.range==r.range
                &&s.radius==BURST_RADIUS&&s.delayTicks==r.life&&s.damage==r.damage&&s.freezeTicks==r.freeze?r:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Row r){
        if(r!=null&&r.defense())return t instanceof Mob foe&&ScopedDevilZerothDefenses.pair(a,foe,i,r==Row.WALL)&&shape(a,i)==r;
        if(r==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||l.dimension()!=Level.OVERWORLD
            ||!l.getServer().isSameThread()||!(t instanceof Mob foe)||t.getClass()!=Zombie.class||t.level()!=l
            ||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t||!l.hasChunkAt(a.blockPosition())||!l.hasChunkAt(t.blockPosition())
            ||a.getTarget()!=t||foe.getTarget()!=a||foe.isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||foe.isBaby()
            ||!DragonDashes.floorPose(a)||!t.onGround()||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<MIN_DISTANCE_SQR||a.distanceToSqr(t)>MAX_DISTANCE_SQR||Math.abs(a.getY()-t.getY())>.6
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,PLAYER_GUARD)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(foe)||!NativeOwnership.singleOwnerLane(a,foe,null)
            ||i.isTemporarySkill()||i.isSubInstance()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||!i.canInteractSkill(a)||shape(a,i)!=r)return false;
        var s=SkillAPI.getSkillsFrom(a);
        return s!=null&&s.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Row r){
        var s=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return !PAYMENT_MISMATCH.contains(a)&&s!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(s.getAura())&&Double.isFinite(s.getMagicule())
            &&s.getMagicule()>=r.cost+max*.10&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean unfrozen(LivingEntity t){
        return !SlayerArts.frozen(t)&&t.getTicksFrozen()==0&&!t.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.FROST));
    }
    private static boolean loadedBox(ServerLevel l,AABB box){
        return l.getWorldBorder().isWithinBounds(box)&&l.hasChunksAt(
            BlockPos.containing(box.minX-1,box.minY-1,box.minZ-1),BlockPos.containing(box.maxX+1,box.maxY+1,box.maxZ+1));
    }
    private static boolean footprint(ServerLevel l,Row r,Vec3 p,Vec3 dir){
        if(r.defense())return loadedBox(l,new AABB(p,p).inflate(8,5,8));
        return r==Row.BOW?loadedBox(l,new AABB(p,p.add(dir.scale(SPEED))).inflate(2))
            :loadedBox(l,new AABB(p.add(0,1,0),p.add(0,1,0)).inflate(BURST_RADIUS+2));
    }
    private static boolean stockCaster(List<?> queue,Mob a){
        return queue.stream().anyMatch(o->!(o instanceof Body b)||b.aci$striker().caster()==a);
    }
    static boolean busy(Mob a){
        if(ScopedDevilZerothDefenses.busy(a))return true;
        return MARKED.values().stream().anyMatch(p->p.f.actor==a);
    }
    private static boolean clearQueues(Mob a){
        try{return !busy(a)&&!stockCaster(ScopedDevilZerothQueues.aci$arrows(),a)&&!stockCaster(ScopedDevilZerothQueues.aci$bursts(),a);}
        catch(RuntimeException|LinkageError unavailable){return false;}
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=shape(a,i);var t=a.getTarget();
        return r!=null&&chargeAuthority(a,t,i)&&!i.isMastered(a)&&budget(a,i,r)&&clearQueues(a)&&ScopedGoldDevilCharge.ready(a,i);
    }
    private static boolean picked(Frame x){
        var a=x.actor;var t=x.foe;var l=x.world;
        if(x.row.defense())return ScopedDevilZerothDefenses.selected(a,t,x.row==Row.WALL);
        if(!loadedBox(l,new AABB(a.getEyePosition(),t.getBoundingBox().getCenter()).inflate(1))
            ||DragonSlayerKit.lookTarget(a,x.row.range)!=t)return false;
        if(x.row==Row.BOW)
            return DragonDashes.same(a.getLookAngle().normalize(),x.dir)&&footprint(l,x.row,x.origin,x.dir);
        return DragonDashes.same(x.center,t.position())&&DragonDashes.same(x.center,SlayerArts.aimPoint(l,a,x.row.range))
            &&footprint(l,x.row,x.center,x.dir);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!(t instanceof Mob foe)||a.getTarget()!=t||!candidate(a,i))return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        return picked(new Frame(a,foe,i,shape(a,i),-1));
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var r=exact(i);return r==null?0:r.defense()?r.range:30;}
    public int castTicks(Mob a,ManasSkillInstance i){var r=shape(a,i);return r==null?0:r.cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var x=new Frame(a,foe,i,shape(a,i),key);ACTIVE.set(x);
        try{
            boolean stopped=ScopedGoldDevilCharge.release(a,t,i,key,stock);
            x.committed=stopped&&!x.revoked&&x.charged&&(x.row.defense()?x.defensive!=null&&x.defensive.body()!=null:x.body!=null)
                &&i.getCoolDown(0)==x.row.cd&&live(a,t,i,x.row);
            if(x.defensive!=null)ScopedDevilZerothDefenses.finished(x.defensive,x.committed);
            return x.committed;
        }catch(Declined decline){return false;}
        finally{
            ACTIVE.remove();
            if(!x.committed&&x.body!=null){x.queue.removeIf(o->o==x.body);MARKED.remove(x.body);}
            if(!x.committed&&x.defensive!=null)ScopedDevilZerothDefenses.finished(x.defensive,false);
        }
    }
    private static boolean armed(Frame x){
        var storage=TensuraStorages.getAbilityFrom(x.actor);
        return !x.revoked&&x.actor.level()==x.world&&chargeAuthority(x.actor,x.foe,x.skill)
            &&storage!=null&&storage.isAbilityInActivePreset(x.key,x.skill.getSkill(),0)&&picked(x)&&clearQueues(x.actor);
    }
    public static boolean scoped(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.actor==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.actor!=a||x.skill!=i||mode!=0||x.key!=key||ticks!=x.row.cast||x.dispatch||x.entered||!armed(x)||!budget(x.actor,i,x.row))throw new Declined();
        x.dispatch=true;try{stock.run();}finally{x.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int ticks,int key,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.actor!=a){stock.run();return;}
        if(!x.dispatch||x.entered||x.skill!=i||mode!=0||key!=x.key||ticks!=x.row.cast)return;
        x.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.actor!=a)return stock.getAsBoolean();
        if(!x.entered||!x.dispatch||x.skill!=i||mode!=0||x.paying||x.charged||!ScopedGoldDevilCharge.released(a)||!armed(x)||!budget(x.actor,i,x.row))return true;
        var s=TensuraStorages.getExistenceFrom(a);double m=s.getMagicule(),p=s.getAura();
        x.paying=true;
        try{
            boolean failed=stock.getAsBoolean();
            x.charged=!failed&&s==TensuraStorages.getExistenceFrom(a)&&Math.abs(m-s.getMagicule()-x.row.cost)<1e-5&&p==s.getAura();
            if(!x.charged&&(m!=s.getMagicule()||p!=s.getAura()||!failed))PAYMENT_MISMATCH.add(x.actor);
            return !x.charged;
        }finally{x.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.actor!=k.caster())return stock.getAsBoolean();
        if(!x.charged||!x.entered||!x.dispatch||x.striker!=null||x.skill!=k.instance()||x.skill.getSkill()!=k.magic()
            ||k.mode()!=0||k.element()!=ArcaneSlayerElement.ICE_DEVIL||!x.skill.getSkillId().equals(k.spell().location())
            ||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;
        if(!x.row.defense())return stock.getAsBoolean()&&x.body!=null;
        boolean wall=x.row==Row.WALL;
        x.defensive=ScopedDevilZerothDefenses.begin(x.actor,x.foe,x.skill,k,wall,()->!x.revoked&&live(x.actor,x.foe,x.skill,x.row));
        return x.defensive!=null&&ScopedDevilZerothDefenses.cast(x.defensive,stock);
    }
    public static boolean enqueue(List<?> q,Object object,SlayerArts.Striker k,boolean bow,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.actor!=k.caster())return stock.getAsBoolean();
        if(!x.charged||!x.dispatch||x.striker!=k||x.body!=null||x.row.defense()||(x.row==Row.BOW)!=bow||!armed(x)
            ||!(object instanceof Body body)||body.aci$bow()!=bow||body.aci$level()!=x.world||body.aci$striker()!=k)throw new Declined();
        if(bow?(!DragonDashes.same(x.origin,body.aci$point())||!DragonDashes.same(x.dir,body.aci$dir())
                    ||body.aci$traveled()!=0||!body.aci$emptyPierced())
              :(!DragonDashes.same(x.center,body.aci$point())||body.aci$at()!=x.world.getGameTime()+x.row.life))throw new Declined();
        if(!stock.getAsBoolean())throw new Declined();
        x.queue=q;x.body=object;MARKED.put(object,new Lease(x,body));return true;
    }
    private static boolean valid(Lease p){
        var f=p.f;var b=p.body;long age=f.world.getGameTime()-p.born;
        return f.committed&&!f.revoked&&age>=0&&age<=f.row.life&&b.aci$striker()==f.striker&&live(f.actor,f.foe,f.skill,f.row)
            &&footprint(f.world,f.row,b.aci$point(),b.aci$dir())
            &&(b.aci$bow()?b.aci$traveled()>=0&&b.aci$traveled()<f.row.range&&DragonDashes.same(b.aci$dir(),f.dir)
                :DragonDashes.same(f.center,b.aci$point())&&DragonSlayerKit.inside(f.foe,f.center.add(0,1,0),BURST_RADIUS));
    }
    public static void sweep(List<?> q,MinecraftServer server){
        if(MARKED.isEmpty()||!server.isSameThread())return;
        var it=MARKED.entrySet().iterator();
        while(it.hasNext()){
            var entry=it.next();Object key=entry.getKey();var p=entry.getValue();
            if(p.f.world.getServer()!=server||p.f.queue!=q)continue;
            boolean present=q.stream().anyMatch(o->o==key);
            if(!present||p.attempted||!valid(p)){
                if(present)q.removeIf(o->o==key);
                it.remove();
            }
        }
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> found){
        var p=MARKED.get(key);if(p==null)return found;
        return !p.attempted&&valid(p)&&unfrozen(p.f.foe)&&found.stream().anyMatch(t->t==p.f.foe)?List.of(p.f.foe):List.of();
    }
    public static boolean strike(Object key,SlayerArts.Striker k,LivingEntity t,float damage,boolean bow,BooleanSupplier stock){
        var p=MARKED.get(key);if(p==null)return stock.getAsBoolean();
        if(p.attempted||p.f.striker!=k||p.f.foe!=t||p.body.aci$bow()!=bow||p.f.row.damage!=damage||!valid(p)||!unfrozen(t))return false;
        p.attempted=true;p.success=stock.getAsBoolean();return p.success;
    }
    public static boolean freeze(Object key,LivingEntity t,int ticks){
        var p=MARKED.get(key);if(p==null)return true;
        if(!p.success||p.frozen||p.f.foe!=t||p.f.row.freeze!=ticks||!valid(p)||!unfrozen(t))return false;
        p.frozen=true;return true;
    }
    public static boolean push(Object key,LivingEntity t,Vec3 vec,double force,boolean bow){
        var p=MARKED.get(key);if(p==null)return true;
        if(!p.success||!p.frozen||p.pushed||p.f.foe!=t||p.body.aci$bow()!=bow||!valid(p)
            ||!DragonDashes.same(vec,bow?p.f.dir:p.f.center.add(0,1,0))||force!=(bow?.4:.6))return false;
        p.pushed=true;return true;
    }
    private static void revoke(Frame f,LivingChangeTargetEvent e){
        if(e.getEntity()==f.actor&&e.getNewAboutToBeSetTarget()!=f.foe
            ||e.getEntity()==f.foe&&e.getNewAboutToBeSetTarget()!=f.actor)f.revoked=true;
    }
    static void target(LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var x=ACTIVE.get();if(x!=null)revoke(x,e);
        for(var p:MARKED.values())if(p.f.world==l)revoke(p.f,e);
        ScopedDevilZerothDefenses.target(e);
    }
    static void leave(EntityLeaveLevelEvent e){
        if(!(e.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        var x=ACTIVE.get();if(x!=null&&(e.getEntity()==x.actor||e.getEntity()==x.foe))x.revoked=true;
        for(var p:MARKED.values())if(p.f.world==l&&(e.getEntity()==p.f.actor||e.getEntity()==p.f.foe))p.f.revoked=true;
        ScopedDevilZerothDefenses.leave(e.getEntity());
    }
    static void stopped(ServerStoppedEvent e){
        ScopedDevilZerothDefenses.stopped(e.getServer());
        // Remove body and metadata together; never turn an old marked task into native unscoped work.
        for(var it=MARKED.entrySet().iterator();it.hasNext();){
            var entry=it.next();var p=entry.getValue();
            if(p.f.world.getServer()!=e.getServer())continue;
            Object key=entry.getKey();p.f.queue.removeIf(o->o==key);it.remove();
        }
    }
}
