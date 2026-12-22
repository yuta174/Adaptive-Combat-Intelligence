package dev.tensura.aci;

import com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit;
import com.github.hvnbael.trnightmare.ability.magic.slayer.*;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;

/** Native school burst scheduling, scoped to the captured foe through its delayed impact and status. */
public enum SchoolBursts implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(ArcaneSpell spell,int fx,int delay,double radius,float damage,double seconds,int seal){}
    private static final Map<String,Lane> LANES=Map.of(
        "crown_of_the_fallen_sun",new Lane(ArcaneSpell.CROWN_OF_THE_FALLEN_SUN,106,30,10,780,5,0),
        "holy_devil_last_rite",new Lane(ArcaneSpell.HOLY_DEVIL_LAST_RITE,125,18,9,800,8,100),
        "crystal_devil_cathedral",new Lane(ArcaneSpell.CRYSTAL_DEVIL_CATHEDRAL,134,16,9,800,0,60));
    private static final double COST=80000,RANGE=32;
    private static final int WINDUP=30,COOLDOWN=60;
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final Map<Mob,Long> RETRY=new WeakHashMap<>();
    private static final Map<Object,Queue> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;final Vec3 center;
        SlayerArts.Striker striker;boolean dispatch,entered,paying,paid,queued;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane f,int key,Vec3 center){this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;this.center=center;}
    }
    private record Queue(Mob a,ServerLevel l,SlayerArts.Striker k,long born,int travel,Lease lease){}
    private static final class Lease {
        final Frame frame; final QueueOwner world; boolean revoked,spent;
        Lease(Frame f,ServerLevel l,int travel){frame=f;world=new QueueOwner(l,l.getGameTime(),travel);}
    }
    private record QueueOwner(ServerLevel l,long born,int travel){}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSchoolBursts
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    static SchoolBursts adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&LANES.containsKey(id.getPath())&&enabled()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();var f=LANES.get(i.getSkillId().getPath());
            if(!i.getSkillId().equals(magic.spell().location())||magic.spell()!=f.spell||!SchoolSlayerArts.canStart(a,magic.spell())
                ||SchoolSlayerArts.cooldown(magic.spell())!=COOLDOWN||magic.getMagiculeCost(a,i,0)!=COST||magic.getCastingTime(i,a)!=WINDUP)return null;
            var cfg=SlayerArts.cfg();
            return switch(f.spell){
                case CROWN_OF_THE_FALLEN_SUN -> {var c=cfg.FallenSun;
                    yield c.castTicks==WINDUP&&c.magiculeCost==COST&&c.cooldown==COOLDOWN&&c.range==RANGE&&c.radius==f.radius
                        &&c.delayTicks==f.delay&&c.damage==f.damage&&c.blindSeconds==f.seconds?f:null;}
                case HOLY_DEVIL_LAST_RITE -> {var c=cfg.LastRite;
                    yield c.castTicks==WINDUP&&c.magiculeCost==COST&&c.cooldown==COOLDOWN&&c.range==RANGE&&c.radius==f.radius
                        &&c.delayTicks==f.delay&&c.damage==f.damage&&c.holySeconds==f.seconds&&c.sealTicks==f.seal?f:null;}
                case CRYSTAL_DEVIL_CATHEDRAL -> {var c=cfg.CrystalCathedral;
                    yield c.castTicks==WINDUP&&c.magiculeCost==COST&&c.cooldown==COOLDOWN&&c.range==RANGE&&c.radius==f.radius
                        &&c.delayTicks==f.delay&&c.damage==f.damage&&c.encaseTicks==f.seal?f:null;}
                default -> null;
            };
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<100||a.distanceToSqr(t)>576||Math.abs(a.getY()-t.getY())>.6
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)||SlayerZones.busy(a)||SchoolZones.busy(a)||SchoolShots.busy(a)||SchoolControl.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=COST+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean busy(Mob a){
        if(!Settings.scopedSchoolBursts||QUEUES.isEmpty())return false;
        return QUEUES.values().stream().anyMatch(q->q.a==a&&q.l==a.level()&&q.l.getGameTime()-q.born<=q.travel+2);
    }
    private static boolean loaded(ServerLevel l,Vec3 at,double size){
        var b=new AABB(at,at).inflate(size+1);
        return l.getWorldBorder().isWithinBounds(b)&&l.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean picking(Mob a,LivingEntity t,Vec3 center,Lane f){
        var l=(ServerLevel)a.level();
        if(!loaded(l,center,f.radius)||!DragonDashes.same(t.position(),center)||!DragonSlayerKit.inside(t,center,f.radius))return false;
        for(int j=0;j<=16;j++)if(!l.hasChunkAt(BlockPos.containing(a.position().lerp(t.position(),j/16.))))return false;
        // Both paths need the same true original ray target; only Night uses it as its zone centre.
        return DragonSlayerKit.lookTarget(a,RANGE)==t&&DragonDashes.same(SlayerArts.aimPoint(l,a,RANGE),center);
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSchoolBursts||busy(a)||a.level().getGameTime()<RETRY.getOrDefault(a,0L))return false;var f=shape(a,i);
        return live(a,a.getTarget(),i,f)&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t||!t.onGround())return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=shape(a,i);return f!=null&&picking(a,t,t.position(),f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:24;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=shape(a,i);var x=new Frame(a,foe,i,f,key,t.position());ACTIVE.set(x);
        boolean accepted=false;
        try{stock.run();accepted=x.paid&&x.queued&&i.onCoolDown(0);return accepted;}
        catch(Declined stopped){return false;}
        finally{
            ACTIVE.remove();
            if(x.paid&&!accepted){
                RETRY.put(a,a.level().getGameTime()+20L*COOLDOWN);
                for(var p:LEASES.values())if(p.frame==x)p.revoked=true;
            }
        }
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        if(busy(x.a)||!live(x.a,x.t,x.i,x.f)||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0))return false;
        return picking(x.a,x.t,x.center,x.f);
    }
    public static boolean scoped(LivingEntity a){var x=ACTIVE.get();return x!=null&&x.a==a;}
    public static void dispatch(LivingEntity a,ManasSkillInstance i,int key,int mode,Runnable stock){
        var x=ACTIVE.get();
        if(x==null||x.a!=a||x.i!=i||x.key!=key||mode!=0||x.dispatch||x.entered||!armed(x)||!budget(x.a,x.i,x.f))throw new Declined();
        x.dispatch=true;try{stock.run();}finally{x.dispatch=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=a){stock.run();return;}
        if(!x.dispatch||x.entered||x.i!=i||mode!=0)return;
        x.entered=true;stock.run();
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(!x.entered||!x.dispatch||x.i!=i||mode!=0||x.paying||x.paid||!armed(x)||!budget(x.a,x.i,x.f))return true;
        x.paying=true;
        try{boolean failed=stock.getAsBoolean();x.paid=!failed;return failed;}finally{x.paying=false;}
    }
    public static boolean cast(SlayerArts.Striker k,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=k.caster())return stock.getAsBoolean();
        if(!x.paid||!x.dispatch||!x.entered||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()||k.mode()!=0||k.spell()!=x.f.spell
            ||!x.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;try{return stock.getAsBoolean()&&x.queued;}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Vec3 center,int travel,double radius,double nativeRange,int fx,BooleanSupplier stock){
        if(!Settings.scopedSchoolBursts||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||!task.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SchoolSlayerArts$Burst"))
                ||!DragonDashes.same(x.center,center)||travel!=x.f.delay||nativeRange!=RANGE||radius!=x.f.radius||fx!=x.f.fx)throw new Declined();
            lease=new Lease(x,l,travel);
        }
        boolean ok=stock.getAsBoolean();
        if(ok){
            QUEUES.put(task,new Queue(a,l,k,l.getGameTime(),travel,lease));
            if(ours){LEASES.put(k,lease);x.queued=true;}
        }else if(ours)throw new Declined();
        return ok;
    }
    private static boolean valid(Lease p){
        Frame f=p.frame;long age=p.world.l.getGameTime()-p.world.born;
        return !p.revoked&&f.a.level()==p.world.l&&age>=0&&age<=p.world.travel+1&&live(f.a,f.t,f.i,f.f)
            &&loaded(p.world.l,f.center,f.f.radius)
            &&DragonSlayerKit.inside(f.t,f.center,f.f.radius);
    }
    public static void sweep(List<?> nativeLines,MinecraftServer server){
        if(QUEUES.isEmpty()||!server.isSameThread())return;
        var it=QUEUES.entrySet().iterator();
        while(it.hasNext()){
            var e=it.next();var q=e.getValue();
            if(q.l.getServer()!=server)continue;
            boolean present=nativeLines.stream().anyMatch(x->x==e.getKey());
            if(!present||q.lease!=null&&(!valid(q.lease))){
                if(present)nativeLines.removeIf(x->x==e.getKey());
                LEASES.remove(q.k);it.remove();
            }
        }
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> nativeList){
        var p=LEASES.get(key);if(p==null)return nativeList;
        return valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static boolean recipient(Object key,LivingEntity t){
        var p=LEASES.get(key);return p==null||valid(p)&&p.frame.t==t;
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        if(p.spent||p.frame.t!=t||!valid(p)||p.world.l.getGameTime()-p.world.born<p.world.travel)return false;
        p.spent=true;return stock.getAsBoolean()&&valid(p);
    }
    public static void target(LivingChangeTargetEvent event){
        if(event.isCanceled()||LEASES.isEmpty()||!(event.getEntity().level() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values()){
            var x=p.frame;
            if(event.getEntity()==x.a&&event.getNewAboutToBeSetTarget()!=x.t||event.getEntity()==x.t&&event.getNewAboutToBeSetTarget()!=x.a)p.revoked=true;
        }
    }
    public static void leave(EntityLeaveLevelEvent event){
        if(LEASES.isEmpty()||!(event.getLevel() instanceof ServerLevel l)||!l.getServer().isSameThread())return;
        for(var p:LEASES.values())if(p.frame.a==event.getEntity()||p.frame.t==event.getEntity())p.revoked=true;
    }
    public static void serverStopped(net.neoforged.neoforge.event.server.ServerStoppedEvent event){
        QUEUES.entrySet().removeIf(e->e.getValue().l.getServer()==event.getServer());
        LEASES.entrySet().removeIf(e->e.getValue().world.l.getServer()==event.getServer());
        RETRY.entrySet().removeIf(e->e.getKey().level().getServer()==event.getServer());
    }
}
