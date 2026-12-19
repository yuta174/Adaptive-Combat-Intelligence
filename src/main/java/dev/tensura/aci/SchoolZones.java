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

/** Native school zones: identity-scoped original-foe damage/pull and self-only Sanctuary healing. */
public enum SchoolZones implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(boolean holy,double cost,int cd,int windup,double min,double reach,double nativeReach,double radius,int duration,int pulses,float damage,double pull,double support,int fx){}
    private static final Map<String,Lane> LANES=Map.of(
        "holy_devil_sanctuary",new Lane(true,15000,18,14,4.5,6.75,7,7,100,5,220,0,.04,122),
        "night_without_stars",new Lane(false,78000,60,30,12,24,32,11,70,7,760,.05,3,115));
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Lease> PULL=new ThreadLocal<>();
    private static final Map<Object,Queue> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;final Vec3 center;
        SlayerArts.Striker striker;boolean dispatch,entered,paying,paid,queued;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane f,int key,Vec3 center){this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;this.center=center;}
    }
    private record Queue(Mob a,ServerLevel l,SlayerArts.Striker k,long born,int travel,Lease lease){}
    private static final class Lease {
        final Frame frame; final QueueOwner world; boolean revoked; long lastPulse=Long.MIN_VALUE;
        Lease(Frame f,ServerLevel l,int travel){frame=f;world=new QueueOwner(l,l.getGameTime(),travel);}
    }
    private record QueueOwner(ServerLevel l,long born,int travel){}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSchoolZones
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    static SchoolZones adapter(ManasSkillInstance i){
        var id=i.getSkillId();
        return id!=null&&id.getNamespace().equals("trnightmare")&&LANES.containsKey(id.getPath())&&enabled()
            &&i.getModes()==1&&i.getSkill().getClass().getName().equals(TYPE)?INPUT:null;
    }
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(adapter(i)==null)return null;
        try{
            var magic=(ArcaneSlayerSpellMagic)i.getSkill();var f=LANES.get(i.getSkillId().getPath());
            if(!i.getSkillId().equals(magic.spell().location())||!SchoolSlayerArts.canStart(a,magic.spell())
                ||SchoolSlayerArts.cooldown(magic.spell())!=f.cd||magic.getMagiculeCost(a,i,0)!=f.cost
                ||magic.getCastingTime(i,a)!=f.windup)return null;
            var cfg=SlayerArts.cfg();
            if(f.holy){
                var c=cfg.HolySanctuary;
                return c.castTicks==f.windup&&c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.radius==f.radius
                    &&c.durationTicks==f.duration&&c.pulses==f.pulses&&c.damage==f.damage&&c.healShare==f.support?f:null;
            }
            var c=cfg.NightWithoutStars;
            return c.castTicks==f.windup&&c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.range==f.nativeReach
                &&c.radius==f.radius&&c.durationTicks==f.duration&&c.pulses==f.pulses
                &&c.damage==f.damage&&c.pull==f.pull&&c.blindSeconds==f.support?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f){
        if(f==null||a.getClass()!=GoblinEntity.class||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()
            ||t==null||t.getClass()!=Zombie.class||t.level()!=l||l.getEntity(a.getUUID())!=a||l.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||a.isBaby()||t.isBaby()
            ||!DragonDashes.floorPose(a)||t.isPassenger()||t.isVehicle()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)<f.min*f.min||a.distanceToSqr(t)>f.reach*f.reach||Math.abs(a.getY()-t.getY())>.6
            ||a.isShiftKeyDown()||a.isUsingItem()||a.isSleeping()||l.getNearestPlayer(a,32)!=null
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)||SlayerZones.busy(a)||SchoolControl.busy(a)
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f)return false;
        var b=SkillAPI.getSkillsFrom(a);return b!=null&&b.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=f.cost+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    static boolean busy(Mob a){
        if(!Settings.scopedSchoolZones||QUEUES.isEmpty())return false;
        return QUEUES.values().stream().anyMatch(q->q.a==a&&q.l==a.level()&&q.l.getGameTime()-q.born<=q.travel+2);
    }
    private static boolean want(Mob a,Lane f){return !f.holy||a.getHealth()<=a.getMaxHealth()*.8f;}
    private static Vec3 center(Mob a,LivingEntity t,Lane f){return f.holy?a.position():t.position();}
    private static boolean loaded(ServerLevel l,Vec3 at,double size){
        var b=new AABB(at,at).inflate(size+1);
        return l.getWorldBorder().isWithinBounds(b)&&l.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean picking(Mob a,LivingEntity t,Vec3 center,Lane f){
        var l=(ServerLevel)a.level();
        if(!loaded(l,center,f.radius)||!DragonDashes.same(center(a,t,f),center)||!DragonSlayerKit.inside(t,center,f.radius))return false;
        for(int j=0;j<=16;j++)if(!l.hasChunkAt(BlockPos.containing(a.position().lerp(t.position(),j/16.))))return false;
        // Both paths need the same true original ray target; only Night uses it as its zone centre.
        return DragonSlayerKit.lookTarget(a,f.nativeReach)==t
            &&(f.holy||DragonDashes.same(SlayerArts.aimPoint(l,a,f.nativeReach),center));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSchoolZones||busy(a))return false;var f=shape(a,i);
        return live(a,a.getTarget(),i,f)&&want(a,f)&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t||!t.onGround())return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=shape(a,i);return f!=null&&picking(a,t,center(a,t,f),f);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public int mode(){return 0;}
    public double priority(){return 86;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:f.reach;}
    public int castTicks(Mob a,ManasSkillInstance i){return ((ArcaneSlayerSpellMagic)i.getSkill()).getCastingTime(i,a);}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}

    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable stock){
        if(ACTIVE.get()!=null||!aim(a,t,i)||!(t instanceof Mob foe))return false;
        var f=shape(a,i);var x=new Frame(a,foe,i,f,key,center(a,t,f));ACTIVE.set(x);
        try{stock.run();return x.paid&&x.queued;}
        catch(Declined stopped){return false;}
        finally{ACTIVE.remove();}
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        if(busy(x.a)||!live(x.a,x.t,x.i,x.f)||!want(x.a,x.f)||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0))return false;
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
        if(!x.paid||!x.dispatch||!x.entered||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()||k.mode()!=0||!(k.spell()==ArcaneSpell.HOLY_DEVIL_SANCTUARY||k.spell()==ArcaneSpell.NIGHT_WITHOUT_STARS)
            ||!x.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;try{return stock.getAsBoolean()&&x.queued;}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Vec3 center,int travel,int pulses,double radius,float damage,int fx,BooleanSupplier stock){
        if(!Settings.scopedSchoolZones||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;Lease lease=null;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued||!armed(x)||!task.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SchoolSlayerArts$Zone"))
                ||!DragonDashes.same(x.center,center)||travel!=x.f.duration||pulses!=x.f.pulses||radius!=x.f.radius||damage!=x.f.damage||fx!=x.f.fx)throw new Declined();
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
        return !p.revoked&&f.a.level()==p.world.l&&age>=0&&age<p.world.travel&&live(f.a,f.t,f.i,f.f)
            &&loaded(p.world.l,f.center,f.f.radius)
            &&(!f.f.holy||DragonSlayerKit.inside(f.a,f.center,f.f.radius))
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
        public static void pull(Object key,Runnable stock){
        var p=LEASES.get(key);
        if(p==null){stock.run();return;}
        if(PULL.get()!=null||p.frame.f.holy||!valid(p))return;
        PULL.set(p);try{stock.run();}finally{PULL.remove();}
    }
    public static List<LivingEntity> pulled(List<LivingEntity> nativeList){
        var p=PULL.get();
        return p==null?nativeList:valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> nativeList,boolean heal){
        var p=LEASES.get(key);if(p==null)return nativeList;
        var target=heal?p.frame.a:p.frame.t;
        return valid(p)&&(!heal||p.frame.f.holy)&&nativeList.stream().anyMatch(e->e==target)?List.of(target):List.of();
    }
    public static boolean recipient(Object key,LivingEntity t,boolean heal){
        var p=LEASES.get(key);
        return p==null||valid(p)&&(heal?p.frame.f.holy&&t==p.frame.a:t==p.frame.t);
    }
    public static boolean strike(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        var p=LEASES.get(k);if(p==null)return stock.getAsBoolean();
        if(p.frame.t!=t||!valid(p))return false;
        long tick=p.world.l.getGameTime();
        if(tick<=p.lastPulse)return false;
        p.lastPulse=tick;
        return stock.getAsBoolean()&&valid(p);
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
    }
}
