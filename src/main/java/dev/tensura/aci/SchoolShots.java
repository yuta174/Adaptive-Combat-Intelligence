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

/** Native SchoolSlayerArts shot launches and shared Prism fan, scoped to exactly one original opponent. */
public enum SchoolShots implements AciApi.Adapter {
    INPUT;
    private static final String TYPE="com.github.hvnbael.trnightmare.ability.magic.slayer.ArcaneSlayerSpellMagic";
    private record Lane(boolean prism,double cost,int cd,int windup,double min,double reach,double range,
        double speed,double radius,float damage,int count,int fx,int lifetime,double fan,double pullRadius,double pull,double blast,float blastDamage){}
    private static final Map<String,Lane> LANES=Map.of(
        "dark_god_maw",new Lane(false,20000,14,20,5,24,30,.7,1.6,280,1,113,46,0,7,.08,5,110),
        "crystal_devil_prism",new Lane(true,18000,14,20,4.6,12,40,2.6,.7,90,5,132,19,24,0,0,0,0));
    private static final class Profile {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Frame> ACTIVE=new ThreadLocal<>();
    private static final ThreadLocal<Lease> PULL=new ThreadLocal<>();
    private static final Map<Object,Queue> QUEUES=new IdentityHashMap<>();
    private static final Map<SlayerArts.Striker,Lease> LEASES=new IdentityHashMap<>();
    private static final class Frame {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;final Vec3 forward;
        SlayerArts.Striker striker;boolean dispatch,entered,paying,paid;int queued;Lease lease;Map<?,?> landed;
        Frame(Mob a,Mob t,ManasSkillInstance i,Lane f,int key,Vec3 forward){this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;this.forward=forward;}
    }
    private record Queue(Mob a,ServerLevel l,SlayerArts.Striker k,long born,int travel,Lease lease){}
    private static final class Lease {
        final Frame frame; final QueueOwner world; boolean revoked;
        Lease(Frame f,ServerLevel l,int travel){frame=f;world=new QueueOwner(l,l.getGameTime(),travel);}
    }
    private record QueueOwner(ServerLevel l,long born,int travel){}
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public static Set<String> ids(){return LANES.keySet();}
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&Settings.scopedSchoolShots
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Profile.MATCH&&StockCastOwnership.pinnedPair();}
    static SchoolShots adapter(ManasSkillInstance i){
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
            if(f.prism){
                var c=cfg.CrystalPrism;
                return c.castTicks==f.windup&&c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.range==f.range
                    &&c.speed==f.speed&&c.hitRadius==f.radius&&c.damage==f.damage&&c.shards==f.count&&c.fanDegrees==f.fan
                    &&c.encaseShards==3&&c.encaseTicks==40?f:null;
            }
            var c=cfg.DarkMaw;
            return c.castTicks==f.windup&&c.magiculeCost==f.cost&&c.cooldown==f.cd&&c.range==f.range
                &&c.speed==f.speed&&c.hitRadius==f.radius&&c.damage==f.damage&&c.pullRadius==f.pullRadius
                &&c.pull==f.pull&&c.blastRadius==f.blast&&c.blastDamage==f.blastDamage?f:null;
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
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||DemonChannels.busy(a)||SlayerHolds.busy(a)||SlayerZones.busy(a)||SchoolZones.busy(a)||SchoolControl.busy(a)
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
    static boolean busy(Mob a){return busy(a,null);}
    private static boolean busy(Mob a,SlayerArts.Striker own){
        return Settings.scopedSchoolShots&&QUEUES.values().stream().anyMatch(q->q.k!=own&&q.a==a&&q.l==a.level()&&q.l.getGameTime()-q.born<=q.travel+2);
    }
    private static Vec3 direction(Vec3 forward,Lane f,int j){
        return f.prism?forward.yRot((float)((j/(f.count-1.)-.5)*Math.toRadians(f.fan))).normalize():forward;
    }
    private static boolean loadedFan(ServerLevel l,Vec3 origin,Vec3 dir,Lane f){
        if(!Double.isFinite(origin.x+origin.y+origin.z+dir.x+dir.y+dir.z)||Math.abs(dir.lengthSqr()-1)>.001)return false;
        AABB b=new AABB(origin,origin);
        for(int j=0;j<f.count;j++)b=b.minmax(new AABB(origin,origin.add(direction(dir,f,j).scale(f.range+2))));
        b=b.inflate(Math.max(f.pullRadius,Math.max(f.blast,f.radius))+1);
        return l.getWorldBorder().isWithinBounds(b)&&l.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),
            BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean selecting(Mob a,LivingEntity t,Lane f){
        var l=(ServerLevel)a.level();
        return loadedFan(l,a.getEyePosition(),a.getLookAngle().normalize(),f)
            &&DragonSlayerKit.lookTarget(a,f.reach)==t;
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        if(!Settings.scopedSchoolShots||busy(a))return false;var f=shape(a,i);
        return live(a,a.getTarget(),i,f)&&DragonDashes.floorPose(a.getTarget())&&budget(a,i,f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());
        var f=shape(a,i);return f!=null&&selecting(a,t,f);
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
        var f=shape(a,i);var x=new Frame(a,foe,i,f,key,a.getLookAngle().normalize());ACTIVE.set(x);
        boolean ok=false;
        try{stock.run();ok=x.paid&&x.queued==f.count&&i.onCoolDown(0);return ok;}
        catch(Declined stopped){return false;}
        finally{if(!ok&&x.lease!=null)x.lease.revoked=true;ACTIVE.remove();}
    }
    private static boolean armed(Frame x){
        var slots=TensuraStorages.getAbilityFrom(x.a);
        if(busy(x.a,x.striker)||!live(x.a,x.t,x.i,x.f)||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0))return false;
        return DragonDashes.same(x.forward,x.a.getLookAngle().normalize())&&selecting(x.a,x.t,x.f);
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
        if(!x.paid||!x.dispatch||!x.entered||x.striker!=null||x.i!=k.instance()||x.i.getSkill()!=k.magic()||k.mode()!=0||!(k.spell()==ArcaneSpell.DARK_GOD_MAW||k.spell()==ArcaneSpell.CRYSTAL_DEVIL_PRISM)
            ||!x.i.getSkillId().equals(k.spell().location())||!Float.isFinite(k.scale())||k.scale()<=.25f||k.scale()>4||!armed(x))return false;
        x.striker=k;try{return stock.getAsBoolean()&&x.queued==x.f.count;}finally{x.striker=null;}
    }
    public static boolean enqueue(SlayerArts.Striker k,Object task,Vec3 dir,int fx,double speed,double range,double radius,float damage,
        Map<?,?> landed,BooleanSupplier stock){
        if(!Settings.scopedSchoolShots||!(k.caster() instanceof Mob a)||a.getClass()!=GoblinEntity.class
            ||!(a.level() instanceof ServerLevel l)||!l.getServer().isSameThread()||!enabled())return stock.getAsBoolean();
        var x=ACTIVE.get();boolean ours=x!=null&&x.a==a;
        int ttl=(int)Math.ceil(range/Math.max(.1,speed))+3;
        if(ours){
            if(!x.paid||x.striker!=k||x.queued>=x.f.count||!armed(x)||!task.getClass().getName().equals(TYPE.replace("ArcaneSlayerSpellMagic","SchoolSlayerArts$Shot"))
                ||fx!=x.f.fx||speed!=x.f.speed||range!=x.f.range||radius!=x.f.radius||damage!=x.f.damage
                ||!DragonDashes.same(dir,direction(x.forward,x.f,x.queued))
                ||(x.f.prism?(landed==null||(x.queued==0?!landed.isEmpty():x.landed!=landed)):landed!=null))throw new Declined();
            if(x.queued==0){
                x.landed=landed;x.lease=new Lease(x,l,x.f.lifetime);LEASES.put(k,x.lease);
            }
            ttl=x.f.lifetime;
        }
        boolean ok=stock.getAsBoolean();
        if(ok){
            QUEUES.put(task,new Queue(a,l,k,l.getGameTime(),ttl,ours?x.lease:null));
            if(ours)x.queued++;
        }else if(ours)throw new Declined();
        return ok;
    }
    private static boolean valid(Lease p){
        Frame f=p.frame;long age=p.world.l.getGameTime()-p.world.born;
        return !p.revoked&&f.queued==f.f.count&&f.a.level()==p.world.l&&age>=0&&age<p.world.travel&&live(f.a,f.t,f.i,f.f)
            &&loadedFan(p.world.l,f.a.getEyePosition(),f.forward,f.f);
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
                it.remove();
            }
        }
        LEASES.entrySet().removeIf(e->e.getValue().world.l.getServer()==server&&QUEUES.values().stream().noneMatch(q->q.k==e.getKey()));
    }
    public static void pull(Object key,Runnable stock){
        var p=LEASES.get(key);
        if(p==null){stock.run();return;}
        if(PULL.get()!=null||p.frame.f.prism||!valid(p))return;
        PULL.set(p);try{stock.run();}finally{PULL.remove();}
    }
    public static List<LivingEntity> pulled(List<LivingEntity> nativeList){
        var p=PULL.get();
        return p==null?nativeList:valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static List<LivingEntity> recipients(Object key,List<LivingEntity> nativeList){
        var p=LEASES.get(key);if(p==null)return nativeList;
        return valid(p)&&nativeList.stream().anyMatch(e->e==p.frame.t)?List.of(p.frame.t):List.of();
    }
    public static boolean hit(Object key,LivingEntity t){var p=LEASES.get(key);return p==null||t==p.frame.t&&valid(p);}
    public static boolean impact(SlayerArts.Striker k,LivingEntity t,BooleanSupplier stock){
        return hit(k,t)&&stock.getAsBoolean();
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
