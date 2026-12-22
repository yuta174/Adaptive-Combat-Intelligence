package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareLuminMagicConfig;
import com.github.hvnbael.trnightmare.entity.lumin.RadiantSpearEntity;
import dev.tensura.aci.mixin.ScopedLuminState;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.core.Direction;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.lang.ref.WeakReference;
import java.util.*;
import java.util.function.BooleanSupplier;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public enum ScopedLumin implements AciApi.Adapter {
    INPUT;
    public static final String PKG="com.github.hvnbael.trnightmare.ability.magic.light.";
    public static final String LUMIN=PKG+"LuminMagic", RAIN=LUMIN+"$Rain", DAWN=LUMIN+"$Dawn";
    public static final String SPEAR="com.github.hvnbael.trnightmare.entity.lumin.RadiantSpearEntity";
    private static final String SPEAR_MARK="aci_private_lumin_spear";
    private enum Lane {
        FLASH("blinding_flash","BlindingFlashMagic",1,600,7,60), JEWELS("jewel_rain","JewelRainMagic",50,52500,22,100),
        SPEAR("radiant_spear","RadiantSpearMagic",10,10000,27,24), DAWN("daybreak","DaybreakMagic",60,70000,12,300),
        STEP("lightspeed_step","LightspeedStepMagic",1,8000,14,1),
        SWORD("light_sword","LightSwordMagic",20,12000,5,400);
        final String id,type;final int cast,cost,range,span;
        Lane(String id,String type,int cast,int cost,int range,int span){
            this.id=id;this.type=PKG+type;this.cast=cast;this.cost=cost;this.range=range;this.span=span;
        }
    }
    private static final class Install {
        static final boolean MATCH=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11);
    }
    private static final ThreadLocal<Lease> ACTIVE=new ThreadLocal<>(), HIT=new ThreadLocal<>();
    private static final ThreadLocal<Flight> FLIGHT=new ThreadLocal<>(), EFFECT=new ThreadLocal<>();
    private record ShotSplit(Flight flight,Entity target,DamageSource one,DamageSource two){}
    private static final ThreadLocal<ShotSplit> SHOT_SPLIT=new ThreadLocal<>();
    private static final Map<RadiantSpearEntity,Flight> SPEARS=new WeakHashMap<>();
    private static final Map<Mob,WeakReference<RadiantSpearEntity>> CASTING_SPEARS=new WeakHashMap<>();
    private static final Map<Mob,Long> STEP_RETRY=new WeakHashMap<>();
    private static final ThreadLocal<Step> STEP=new ThreadLocal<>();
    private record StepSplit(Step burst,Entity target,DamageSource one,DamageSource two){}
    private static final ThreadLocal<StepSplit> STEP_SPLIT=new ThreadLocal<>();
    private static final class Step{
        final Lease x;final Vec3 from,to;final DamageSource d;final float amount;
        boolean tried,killed,moved,dealing;
        Step(Lease x,Vec3 from,Vec3 to,DamageSource d,float amount){
            this.x=x;this.from=from;this.to=to;this.d=d;this.amount=amount;
        }
    }
    private static final class Flight {
        final Lease x;final WeakReference<RadiantSpearEntity> projectile;final float pierce,burst;
        final Vec3 origin,velocity;boolean struck,burstTried,damageTried;DamageSource source;
        Flight(Lease x,RadiantSpearEntity p,float pierce,float burst){
            this.x=x;projectile=new WeakReference<>(p);origin=p.position();velocity=p.getDeltaMovement();this.pierce=pierce;this.burst=burst;
        }
        boolean attached(){
            var p=projectile.get();
            return p!=null&&!p.isRemoved()&&p.level()==x.w&&p.getOwner()==x.a&&SPEARS.get(p)==this
                &&x.committed&&x.open()&&p.position().distanceToSqr(origin)<1849
                &&p.getDeltaMovement().distanceToSqr(velocity)<.000001;
        }
    }
    private record Split(Lease lane,Entity target,DamageSource first,DamageSource second){}
    private static final ThreadLocal<Split> SPLIT=new ThreadLocal<>();
    private static final Map<UUID,Lease> LOCKS=new HashMap<>();
    private static final Map<Mob,WeakReference<Lease>> RAINING=new WeakHashMap<>();
    private static final class Declined extends RuntimeException {Declined(){super(null,null,false,false);}}
    public interface RainCarrier {
        LivingEntity aci$luminOwner();
        Lease aci$luminLease();
        void aci$luminLease(Lease lease);
    }
    public static final class Lease {
        final Mob a,t;final ManasSkillInstance i;final Lane f;final int key;final ServerLevel w;final long born;
        boolean paying,paid,entered,dropped,dropping,committed,revoked,blindTried,spearAdmitted,stepMoved;
        Object nativeLock; Vec3 center; float rainDamage; ScopedLuminSword.Sword sword;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane f,int key){
            this.a=a;this.t=t;this.i=i;this.f=f;this.key=key;w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean open(){long now=w.getGameTime();return !revoked&&now>=born&&now-born<f.span
            &&live(a,t,i,f,f==Lane.FLASH&&dropped);}
        boolean field(){return (f==Lane.JEWELS||f==Lane.DAWN)&&committed&&center!=null&&open()
            &&loaded(w,center,f==Lane.DAWN?18:13);}
        boolean rain(LivingEntity target){return target==t&&field()
            &&target.position().distanceToSqr(center)<=(f==Lane.DAWN?300:170);}
        boolean armed(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return open()&&slots!=null&&slots.isAbilityInActivePreset(key,i.getSkill(),0);
        }
    }
    private static boolean enabled(){return Settings.enabled&&Settings.verifiedDefaults&&(Settings.scopedLumin||Settings.scopedLuminSword)
        &&Settings.nightmaresMagic&&!Settings.legacyNativeAdapters&&Install.MATCH&&StockCastOwnership.pinnedPair();}
    private static Lane shape(Mob a,ManasSkillInstance i){
        if(i==null||i.getSkillId()==null||!enabled()||i.getModes()!=1||!"trnightmare".equals(i.getSkillId().getNamespace())
            ||!(i.getSkill() instanceof Magic m))return null;
        try{
            Lane f=null;for(var q:Lane.values())if(q.id.equals(i.getSkillId().getPath())&&q.type.equals(m.getClass().getName()))f=q;
            if(f==null||(f==Lane.SWORD?!Settings.scopedLuminSword:!Settings.scopedLumin)||a!=null&&(m.getCastingTime(i,a)!=f.cast||m.getMagiculeCost(a,i,0)!=f.cost||m.getAuraCost(a,i,0)!=0))return null;
            var c=NightmareLuminMagicConfig.get();
            if(f==Lane.FLASH){var s=c.Flash;return s.castTicks==0&&s.radius==8&&s.blindTicks==80&&s.targetLockTicks==60
                &&s.screenFlashTicks==14&&s.cooldown==10?f:null;}
            if(f==Lane.SPEAR){var s=c.RadiantSpear;return s.cooldown==8&&s.speed==2.2&&s.range==40&&s.pierceDamage==90.63f
                &&s.burstDamage==72.5f&&s.burstRadius==3.5&&s.burstKnockback==.6?f:null;}
            if(f==Lane.DAWN){var s=c.Daybreak;return s.cooldown==120&&s.aimRange==40&&s.radius==16&&s.durationTicks==300
                &&s.damagePerSecond==16&&s.darkMultiplier==2.5f&&s.burnSeconds==3&&s.regenerationAmplifier==1?f:null;}
            if(f==Lane.SWORD){var s=c.LightSword;return s.cooldown==20&&s.durationTicks==400&&s.extraReach==1.5
                &&s.lightFraction==.25f&&s.sweepLength==4&&s.sweepWidth==1.6&&s.sweepFraction==.5f?f:null;}
            if(f==Lane.STEP){var s=c.LightspeedStep;return s.castTicks==0&&s.cooldown==6&&s.distance==24&&s.damage==54.38f&&s.pathRadius==1.5
                &&s.noFallTicks==40?f:null;}
            var s=c.JewelRain;return s.aimRange==40&&s.radius==12&&s.durationTicks==100&&s.hitInterval==5
                &&s.damage==24&&s.maxHitsPerTarget==20&&s.cooldown==60?f:null;
        }catch(RuntimeException|LinkageError unavailable){return null;}
    }
    static ScopedLumin adapter(ManasSkillInstance i){return shape(null,i)==null?null:INPUT;}
    private static boolean loaded(ServerLevel w,Vec3 p,double r){
        if(p==null||!Double.isFinite(p.x+p.y+p.z))return false;
        var b=new AABB(p,p).inflate(r);
        return w.getWorldBorder().isWithinBounds(b)
            &&w.hasChunksAt(BlockPos.containing(b.minX,b.minY,b.minZ),BlockPos.containing(b.maxX,b.maxY,b.maxZ));
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane f,boolean allowDropped){
        if(f==null||a.getClass()!=(f==Lane.SWORD?Zombie.class:GoblinEntity.class)||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()
            ||t==null||t.getClass()!=(f==Lane.DAWN?Skeleton.class:f==Lane.SWORD?GoblinEntity.class:Zombie.class)||t.level()!=w||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||a.getTarget()!=t||((Mob)t).getTarget()!=a&&(!allowDropped||((Mob)t).getTarget()!=null)
            ||((Mob)t).isNoAi()||t.isInvulnerable()||!t.isPickable()||a.isBaby()||t.isBaby()
            ||!Combat.eligibleBaseDelayedAttack(a,t)||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)
            ||!a.hasLineOfSight(t)||a.distanceToSqr(t)>f.range*f.range||w.getNearestPlayer(a,44)!=null
            ||!NativeOwnership.confirmedUnowned(a)||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)
            ||NativeOrigins.changing(a)||DragonForceModes.carrying(a)||a.isSleeping()||a.isUsingItem()
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.getMastery()<0||i.isMastered(a)||!i.canInteractSkill(a)
            ||shape(a,i)!=f||!loaded(w,a.getEyePosition(),f==Lane.SWORD?8:f==Lane.FLASH?9:42)
            ||f==Lane.SWORD&&(i.isSubInstance()||!ScopedLuminSword.actorPair(a,(Mob)t)))return false;
        var storage=SkillAPI.getSkillsFrom(a);
        return storage!=null&&storage.getSkill(i.getSkillId()).orElse(null)==i;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane f){
        var v=TensuraStorages.getExistenceFrom(a);double max=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return v!=null&&Double.isFinite(max)&&max>0&&Double.isFinite(v.getMagicule())
            &&v.getMagicule()>=f.cost+.1*max&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean vacant(Mob a,LivingEntity t,Lane f){
        if(f==Lane.SWORD)return ScopedLuminSword.vacant(a);
        if(f==Lane.FLASH)return !t.hasEffect(MobEffects.BLINDNESS)&&!ScopedLuminState.aci$locks().containsKey(t.getUUID());
        if(f==Lane.SPEAR){var x=CASTING_SPEARS.get(a);var p=x==null?null:x.get();return p==null||p.isRemoved();}
        if(f==Lane.STEP){
            var nativeExpiry=ScopedLuminState.aci$noFall().get(a.getUUID());
            return (nativeExpiry==null||nativeExpiry instanceof Long tick&&tick<=a.level().getGameTime())
                &&a.level().getGameTime()>=STEP_RETRY.getOrDefault(a,0L)&&!a.isPassenger()&&!a.isVehicle();
        }
        return ScopedLuminState.aci$rains().stream().noneMatch(r->!(r instanceof RainCarrier c)||c.aci$luminOwner()==a)
            &&ScopedLuminState.aci$dawns().stream().noneMatch(r->!(r instanceof RainCarrier c)||c.aci$luminOwner()==a);
    }
    private static Vec3 rainAim(ServerLevel w,Mob a,LivingEntity t,Lane f){
        var hit=ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,40,1.5,true,true,true);
        if(hit!=t)return null;
        var p=ScopedLuminState.aci$aim(w,a,40);
        return p!=null&&p.distanceToSqr(t.position())<=4&&loaded(w,p,f==Lane.DAWN?18:13)?p:null;
    }
    private static Vec3 spearOrigin(Mob a){
        return a.getEyePosition().add(a.getLookAngle().scale(.8)).add(0,-.1,0);
    }
    private static boolean spearAim(ServerLevel w,Mob a,LivingEntity t,Vec3 origin,Vec3 direction){
        if(origin==null||direction==null||!Double.isFinite(origin.x+origin.y+origin.z+direction.x+direction.y+direction.z)
            ||Math.abs(direction.lengthSqr()-1)>.001||a.distanceToSqr(t)<9)return false;
        var end=origin.add(direction.scale(40));var expected=t.getBoundingBox().inflate(.45).clip(origin,end);
        return expected.isPresent()&&DirectVoiceCannon.loaded(w,origin,end)
            &&DirectVoiceCannon.clear(w,a,origin,expected.get());
    }
    private static Vec3 stepRoute(ServerLevel w,Mob a,LivingEntity t){
        var pos=a.position();
        if(!DragonDashes.floorPose(a)||Math.abs(a.getLookAngle().y)>.0001||a.isPassenger()||a.isVehicle()
            ||a.hasEffect(TensuraMobEffects.getReference(TensuraMobEffects.SPATIAL_BLOCKADE))
            ||!loaded(w,pos,26))return null;
        var to=ScopedLuminState.aci$stepTarget(w,a);
        return to!=null&&stepRoom(w,a,t,pos,to,true)?to:null;
    }
    private static boolean stepRoom(ServerLevel w,Mob a,LivingEntity t,Vec3 from,Vec3 to,boolean requireCross){
        var motion=to.subtract(from);double horizontal=motion.horizontalDistance();
        if(!Double.isFinite(horizontal)||horizontal<3||horizontal>24.0001||Math.abs(motion.y)>.001
            ||!a.position().equals(from)||!loaded(w,from,26)||!loaded(w,to,3))return false;
        var box=a.getBoundingBox();var endpoint=box.move(motion);
        var under=BlockPos.containing(to.x,to.y-.05,to.z);
        if(!w.noCollision(a,endpoint)||!w.getWorldBorder().isWithinBounds(endpoint)
            ||w.containsAnyLiquid(endpoint)||!w.getBlockState(under).isFaceSturdy(w,under,Direction.UP))return false;
        var start=from.add(0,a.getBbHeight()*.5,0);var end=to.add(0,a.getBbHeight()*.5,0);
        if(requireCross&&(t==null||t.getBoundingBox().inflate(.4).clip(start,end).isEmpty()))return false;
        if(w.getEntities(a,box.minmax(endpoint).inflate(.5),other->other!=t&&other.isAlive()&&other.isPickable())
            .stream().anyMatch(e->e.getBoundingBox().inflate(.4).clip(start,end).isPresent()))return false;
        int cuts=(int)Math.ceil(horizontal*4);
        for(int step=1;step<=cuts;step++){
            var mid=box.move(motion.scale(step/(double)cuts));
            if(w.containsAnyLiquid(mid)||!w.getWorldBorder().isWithinBounds(mid))return false;
            for(var hit:w.getBlockCollisions(a,mid))if(!hit.isEmpty())return false;
        }
        return true;
    }
    private static boolean aimReady(Mob a,LivingEntity t,Lane f){
        return f==Lane.FLASH||f==Lane.SWORD||f==Lane.STEP&&stepRoute((ServerLevel)a.level(),a,t)!=null||(f==Lane.JEWELS||f==Lane.DAWN)&&rainAim((ServerLevel)a.level(),a,t,f)!=null
            ||f==Lane.SPEAR&&spearAim((ServerLevel)a.level(),a,t,spearOrigin(a),ScopedLuminState.aci$direction(a,spearOrigin(a),40));
    }
    static boolean candidate(Mob a,ManasSkillInstance i){
        var f=shape(a,i);var t=a.getTarget();
        return live(a,t,i,f,false)&&vacant(a,t,f)&&budget(a,i,f)&&DragonDashes.floorPose(a)
            &&(f!=Lane.DAWN||a.getHealth()<a.getMaxHealth()*.9f);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        if(!candidate(a,i)||a.getTarget()!=t)return false;
        var f=shape(a,i);
        var direction=f==Lane.STEP?new Vec3(t.getX(),a.getEyeY(),t.getZ()):t.getBoundingBox().getCenter();
        a.lookAt(Anchor.EYES,direction);a.setYHeadRot(a.getYRot());
        return aimReady(a,t,f);
    }
    public AciApi.Role role(){return AciApi.Role.CONTROL;}
    public int mode(){return 0;}
    public double priority(){return 85;}
    public double range(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?0:f.range;}
    public int castTicks(Mob a,ManasSkillInstance i){var f=shape(a,i);return f==null?-1:f.cast;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int key,Runnable original){
        if(ACTIVE.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var f=shape(a,i);if(f==null)return false;
        var x=new Lease(a,foe,i,f,key);ACTIVE.set(x);
        try{original.run();x.committed=x.paid&&x.entered&&(f==Lane.SWORD?!i.onCoolDown(0):i.onCoolDown(0))
            &&(f==Lane.SWORD?ScopedLuminSword.admitted(x):f==Lane.FLASH?x.nativeLock!=null&&ScopedLuminState.aci$locks().get(t.getUUID())==x.nativeLock:f==Lane.SPEAR?x.spearAdmitted:f==Lane.STEP?x.stepMoved:x.center!=null);return x.committed;}
        catch(Declined denied){return false;}
        finally{if(!x.committed){
            x.revoked=true;releaseLock(x);
            if(x.paid&&x.f==Lane.STEP)STEP_RETRY.put(x.a,x.w.getGameTime()+120);
        }ACTIVE.remove();}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.paid||x.paying||x.entered||x.i!=i||mode!=0||!x.armed()||!vacant(x.a,x.t,x.f)||!budget(x.a,i,x.f)
            ||!aimReady(x.a,x.t,x.f))return true;
        x.paying=true;
        try{
            var store=x.f==Lane.SWORD?TensuraStorages.getExistenceFrom(a):null;
            if(x.f==Lane.SWORD&&(store==null||!Double.isFinite(store.getMagicule())||!Double.isFinite(store.getAura())))return true;
            double before=store==null?0:store.getMagicule(),aura=store==null?0:store.getAura();
            boolean bad=original.getAsBoolean();
            x.paid=!bad&&(store==null||store==TensuraStorages.getExistenceFrom(a)
                &&Math.abs(before-store.getMagicule()-x.f.cost)<1.e-5&&store.getAura()==aura);
            return !x.paid;
        }finally{x.paying=false;}
    }
    public static void enter(LivingEntity a,ManasSkillInstance i,int mode,Runnable original){
        var x=ACTIVE.get();if(x==null||x.a!=a){original.run();return;}
        if(x.i!=i||mode!=0||x.entered||!x.paid||!x.armed()||!vacant(x.a,x.t,x.f)||!aimReady(x.a,x.t,x.f))throw new Declined();
        x.entered=true;original.run();
        if(x.f==Lane.SWORD?!ScopedLuminSword.admitted(x):x.f==Lane.FLASH?x.nativeLock==null:x.f==Lane.SPEAR?!x.spearAdmitted:x.f==Lane.STEP?!x.stepMoved:x.center==null)throw new Declined();
    }
    static Lease activeSword(LivingEntity a){
        var x=ACTIVE.get();return x!=null&&x.a==a&&x.f==Lane.SWORD?x:null;
    }
    static boolean swordEntry(Lease x){
        return x!=null&&x.f==Lane.SWORD&&x.paid&&x.entered&&x.armed();
    }
    static boolean swordRoute(ManasSkillInstance i){return shape(null,i)==Lane.SWORD;}
    public static <T extends Entity> List<T> flashTargets(LivingEntity a,List<T> source){
        var x=ACTIVE.get();return x==null||x.a!=a?source:
            source.stream().filter(t->t==x.t&&x.entered&&x.f==Lane.FLASH&&x.armed()).toList();
    }
    public static boolean flashBlind(LivingEntity target,Entity caster,MobEffectInstance effect,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=caster)return stock.getAsBoolean();
        if(x.t!=target||x.f!=Lane.FLASH||!x.entered||!x.armed()||x.blindTried
            ||target.hasEffect(MobEffects.BLINDNESS)||!effect.is(MobEffects.BLINDNESS)||effect.getDuration()!=80||effect.getAmplifier()!=0)return false;
        x.blindTried=true;return stock.getAsBoolean();
    }
    public static void drop(Mob target,LivingEntity caster,Runnable stock){
        var x=ACTIVE.get();if(x==null||x.a!=caster){stock.run();return;}
        if(x.t!=target||x.f!=Lane.FLASH||!x.entered||!x.blindTried||!x.armed()||x.dropping||x.dropped
            ||ScopedLuminState.aci$locks().containsKey(target.getUUID()))return;
        x.dropping=true;try{stock.run();x.dropped=target.getTarget()==null;}finally{x.dropping=false;}
    }
    public static Object lock(LivingEntity a,Map<Object,Object> map,Object key,Object nativeLock,java.util.function.Supplier<Object> stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.get();
        if(x.f!=Lane.FLASH||!x.entered||!x.dropped||!x.armed()||x.nativeLock!=null||!x.t.getUUID().equals(key)
            ||map!=(Object)ScopedLuminState.aci$locks()||map.containsKey(key)||LOCKS.containsKey(key)
            ||!nativeLock.getClass().getName().equals(LUMIN+"$Lock"))throw new Declined();
        Object before=stock.get();if(map.get(key)!=nativeLock)throw new Declined();x.nativeLock=nativeLock;LOCKS.put(x.t.getUUID(),x);return before;
    }
    private static void releaseLock(Lease x){
        if(x.nativeLock!=null){
            ScopedLuminState.aci$locks().remove(x.t.getUUID(),x.nativeLock);
            LOCKS.remove(x.t.getUUID(),x);
        }
    }
    public static void lockedDrop(Mob t,LivingEntity a,Runnable stock){
        var x=LOCKS.get(t.getUUID());
        if(x==null||ScopedLuminState.aci$locks().get(t.getUUID())!=x.nativeLock){stock.run();return;}
        if(x.t==t&&x.a==a&&t.getTarget()==a&&x.committed&&x.open()){
            x.dropping=true;try{stock.run();}finally{x.dropping=false;}
        }
    }
    private static boolean source(DamageSource d,Lease x){return d!=null&&d.getEntity()==x.a&&d instanceof TensuraDamageSource n
        &&n.tensura$getAbilityInstance()==x.i&&n.tensura$getAbilityMode()==0;}
    public static boolean rainStart(Object entry,ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,float damage,BooleanSupplier stock){
        return fieldStart(entry,w,a,d,center,damage,false,stock);
    }
    public static boolean fieldStart(Object entry,ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,float damage,boolean dawn,BooleanSupplier stock){
        var x=ACTIVE.get();if(x==null||x.a!=a)return stock.getAsBoolean();
        if(x.f!=(dawn?Lane.DAWN:Lane.JEWELS)||!x.entered||!x.armed()||!source(d,x)||x.w!=w||x.center!=null
            ||!vacant(x.a,x.t,x.f)||!(entry instanceof RainCarrier c)||c.aci$luminOwner()!=a||!entry.getClass().getName().equals(dawn?DAWN:RAIN)
            ||center==null||!center.equals(rainAim(w,x.a,x.t,x.f))||!Float.isFinite(damage)||damage<=0||damage>(dawn?64:96))
            throw new Declined();
        c.aci$luminLease(x);if(!stock.getAsBoolean()){c.aci$luminLease(null);throw new Declined();}
        x.center=center;x.rainDamage=damage;RAINING.put(x.a,new WeakReference<>(x));return true;
    }
    public static <T extends Entity> List<T> rainTargets(Lease x,List<T> original){
        return x==null?original:original.stream().filter(t->t==x.t&&x.rain(x.t)).toList();
    }
    public static boolean rainDamage(Lease x,LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        if(x==null)return stock.getAsBoolean();
        if(!x.rain(t)||!source(d,x)||amount!=x.rainDamage&&(x.f!=Lane.DAWN||amount!=x.rainDamage*2.5f))return false;
        var previous=HIT.get();HIT.set(x);try{return stock.getAsBoolean();}finally{if(previous==null)HIT.remove();else HIT.set(previous);}
    }
    public static boolean split(Entity t,DamageSource first,DamageSource second,BooleanSupplier stock){
        var y=STEP.get();
        if(y!=null&&y.dealing&&y.x.t==t&&source(first,y.x)&&source(second,y.x)){
            if(!y.x.armed())return false;
            var saved=STEP_SPLIT.get();STEP_SPLIT.set(new StepSplit(y,t,first,second));
            try{return stock.getAsBoolean();}finally{if(saved==null)STEP_SPLIT.remove();else STEP_SPLIT.set(saved);}
        }
        var x=HIT.get();if(x==null||x.t!=t||!source(first,x)||!source(second,x)){
            var f=FLIGHT.get();
            if(f==null||f.source==null||f.x.t!=t||!source(first,f.x)||!source(second,f.x))return stock.getAsBoolean();
            if(!f.attached())return false;
            var saved=SHOT_SPLIT.get();SHOT_SPLIT.set(new ShotSplit(f,t,first,second));
            try{return stock.getAsBoolean();}finally{if(saved==null)SHOT_SPLIT.remove();else SHOT_SPLIT.set(saved);}
        }
        if(!x.rain(x.t))return false;
        var s=SPLIT.get();SPLIT.set(new Split(x,t,first,second));try{return stock.getAsBoolean();}finally{if(s==null)SPLIT.remove();else SPLIT.set(s);}
    }
    public static boolean splitFollowup(Entity t,DamageSource first,DamageSource second){
        var st=STEP_SPLIT.get();
        if(st!=null&&st.target==t&&st.one==first&&st.two==second&&!st.burst.x.armed())return false;
        var q=SHOT_SPLIT.get();
        if(q!=null&&q.target==t&&q.one==first&&q.two==second&&!q.flight.attached())return false;
        var s=SPLIT.get();return s==null||s.target!=t||s.first!=first||s.second!=second||s.lane.rain(s.lane.t);
    }
    public static boolean step(ServerLevel w,LivingEntity a,DamageSource d,float amount,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.f!=Lane.STEP||w!=x.w||!x.entered||!x.paid||!x.armed()||!vacant(x.a,x.t,x.f)||x.stepMoved||STEP.get()!=null
            ||!source(d,x)||!Float.isFinite(amount)||amount<=0||amount>218)return false;
        var p=stepRoute(w,x.a,x.t);if(p==null)return false;
        var y=new Step(x,x.a.position(),p,d,amount);STEP.set(y);
        try{boolean did=original.getAsBoolean();x.stepMoved=did&&y.moved;return x.stepMoved;}
        finally{STEP.remove();}
    }
    public static Vec3 stepTarget(ServerLevel w,LivingEntity a,java.util.function.Supplier<Vec3> original){
        var y=STEP.get();var nativeEnd=original.get();
        if(y==null||y.x.a!=a)return nativeEnd;
        return w==y.x.w&&y.to.equals(nativeEnd)&&y.x.armed()&&stepRoom(w,y.x.a,y.x.t,y.from,y.to,true)?nativeEnd:null;
    }
    public static List<LivingEntity> stepTargets(LivingEntity a,List<LivingEntity> selected){
        var y=STEP.get();return y==null||y.x.a!=a?selected:
            selected.stream().filter(t->t==y.x.t&&y.x.armed()).toList();
    }
    public static boolean stepDamage(LivingEntity t,DamageSource d,float amount,BooleanSupplier stock){
        var y=STEP.get();if(y==null)return stock.getAsBoolean();
        if(t!=y.x.t||d!=y.d||amount!=y.amount||y.tried||!y.x.armed())return false;
        y.tried=true;y.dealing=true;
        try{boolean changed=stock.getAsBoolean();y.killed=changed&&t.isDeadOrDying();return changed;}
        finally{y.dealing=false;}
    }
    public static void stepMove(LivingEntity a,Vec3 to,Runnable original){
        var y=STEP.get();if(y==null||y.x.a!=a){original.run();return;}
        var x=y.x;var slots=TensuraStorages.getAbilityFrom(a);var learned=SkillAPI.getSkillsFrom(a);
        boolean ownLethal=y.killed&&!x.t.isAlive()&&(x.a.getTarget()==null||x.a.getTarget()==x.t);
        if(y.moved||!y.tried||!to.equals(y.to)||a.level()!=x.w||!a.isAlive()||a.isPassenger()||a.isVehicle()
            ||!NativeOwnership.confirmedUnowned(a)||!enabled()||StockCastOwnership.blocksAci(x.a)
            ||slots==null||!slots.isAbilityInActivePreset(x.key,x.i.getSkill(),0)
            ||learned==null||learned.getSkill(x.i.getSkillId()).orElse(null)!=x.i
            ||!ownLethal&&!x.armed()||!stepRoom(x.w,x.a,x.t,y.from,y.to,!ownLethal))throw new Declined();
        original.run();y.moved=a.level()==x.w&&a.position().distanceToSqr(y.to)<.0025;
        if(!y.moved)throw new Declined();
    }
    public static Object stepNoFall(Map<Object,Object> map,Object key,Object until,java.util.function.Supplier<Object> stock){
        var y=STEP.get();if(y==null)return stock.get();
        if(!y.moved||map!=(Object)ScopedLuminState.aci$noFall()||!y.x.a.getUUID().equals(key)
            ||!(until instanceof Long stamp)||stamp!=y.x.w.getGameTime()+40)return map.get(key);
        var prior=map.get(key);return prior instanceof Long active&&active>y.x.w.getGameTime()?prior:stock.get();
    }
    public static boolean dawnAlive(Lease x){return x==null||x.f==Lane.DAWN&&x.field();}
    public static <T extends Entity> List<T> dawnTargets(Lease x,List<T> selected){
        if(x==null)return selected;
        return selected.stream().filter(t->t==x.a&&dawnAlive(x)||t==x.t&&x.rain(x.t)).toList();
    }
    public static boolean dawnRegen(Lease x,LivingEntity t,MobEffectInstance effect,Entity a,BooleanSupplier original){
        return (x==null||t==x.a&&a==x.a&&dawnAlive(x)&&effect.is(MobEffects.REGENERATION)
            &&effect.getDuration()==50&&effect.getAmplifier()==1)&&original.getAsBoolean();
    }
    public static boolean dawnFire(Lease x,LivingEntity t,int ticks){
        return x==null||x.f==Lane.DAWN&&x.rain(t)&&t.getClass()==Skeleton.class&&ticks==Math.max(t.getRemainingFireTicks(),60);
    }
    public static boolean spearSpawn(ServerLevel w,Entity entity,LivingEntity a,ManasSkillInstance skill,Object magic,int mode,
        float pierce,float burst,double radius,double impulse,Vec3 pos,Vec3 direction,double speed,double range,BooleanSupplier original){
        var x=ACTIVE.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.f!=Lane.SPEAR||x.i!=skill||x.i.getSkill()!=magic||mode!=0||w!=x.w||!x.entered||!x.paid||!x.armed()
            ||x.spearAdmitted||!vacant(x.a,x.t,x.f)||!(entity instanceof RadiantSpearEntity p)||p.getClass()!=RadiantSpearEntity.class
            ||p.getOwner()!=a||p.level()!=w||p.shouldBeSaved()||p.getMode()!=0||p.getDamage()!=pierce
            ||!Float.isFinite(pierce)||pierce<=0||pierce>365||!Float.isFinite(burst)||burst<=0||burst>290
            ||radius!=3.5||impulse!=.6||speed!=2.2||range!=40||pos==null||direction==null
            ||pos.distanceToSqr(spearOrigin(x.a))>.000001||!pos.equals(p.position())
            ||p.getDeltaMovement().distanceToSqr(direction.scale(speed))>.000001
            ||!spearAim(w,x.a,x.t,pos,direction)||direction.distanceToSqr(ScopedLuminState.aci$direction(a,pos,40))>.000001)
            throw new Declined();
        p.getPersistentData().putBoolean(SPEAR_MARK,true);
        var f=new Flight(x,p,pierce,burst);SPEARS.put(p,f);
        if(!original.getAsBoolean()){SPEARS.remove(p);p.discard();throw new Declined();}
        x.spearAdmitted=true;CASTING_SPEARS.put(x.a,new WeakReference<>(p));return true;
    }
    public static void spearTick(Entity p,Runnable original){
        if(!(p.level() instanceof ServerLevel)||!p.getPersistentData().getBoolean(SPEAR_MARK)){original.run();return;}
        var f=p instanceof RadiantSpearEntity spear?SPEARS.get(spear):null;
        if(f==null||!f.attached()||FLIGHT.get()!=null||!loaded(f.x.w,p.position(),5)
            ||!loaded(f.x.w,p.position().add(p.getDeltaMovement()),5)){
            p.discard();return;
        }
        FLIGHT.set(f);try{original.run();}finally{FLIGHT.remove();}
    }
    public static void spearStrike(Entity p,LivingEntity caster,LivingEntity victim,Runnable original){
        var f=FLIGHT.get();if(f==null||f.projectile.get()!=p){original.run();return;}
        if(f.attached()&&f.x.a==caster&&f.x.t==victim&&!f.struck){
            f.struck=true;original.run();
        }
    }
    public static boolean spearDamage(Entity p,LivingEntity victim,DamageSource source,float amount,BooleanSupplier original){
        var f=FLIGHT.get();if(f==null||f.projectile.get()!=p)return original.getAsBoolean();
        if(!f.struck||f.damageTried||!f.attached()||f.x.t!=victim||amount!=f.pierce||!source(source,f.x))return false;
        f.damageTried=true;return executeSpearDamage(f,source,original);
    }
    public static void spearBurst(ServerLevel world,LivingEntity caster,DamageSource d,Vec3 center,LivingEntity excluded,
                                  float damage,double radius,double impulse,Runnable original){
        var f=FLIGHT.get();if(f==null||f.x.a!=caster){original.run();return;}
        if(!f.attached()||f.burstTried||world!=f.x.w||!source(d,f.x)||damage!=f.burst||radius!=3.5||impulse!=.6
            ||excluded!=null&&excluded!=f.x.t||!loaded(world,center,5))return;
        f.burstTried=true;var old=EFFECT.get();EFFECT.set(f);
        try{original.run();}finally{if(old==null)EFFECT.remove();else EFFECT.set(old);}
    }
    public static java.util.function.Predicate<LivingEntity> spearPredicate(LivingEntity caster,DamageSource d,
                                                        java.util.function.Predicate<LivingEntity> predicate){
        var f=EFFECT.get();
        return f==null||f.x.a!=caster||!source(d,f.x)?predicate:
            victim->victim==f.x.t&&f.attached()&&predicate.test(victim);
    }
    public static boolean burstDamage(LivingEntity t,DamageSource d,float damage,BooleanSupplier stock){
        var f=EFFECT.get();if(f==null||!source(d,f.x))return stock.getAsBoolean();
        return f.attached()&&f.x.t==t&&damage==f.burst&&executeSpearDamage(f,d,stock);
    }
    public static boolean burstPush(LivingEntity t,DamageSource d,double amount){
        var f=EFFECT.get();return f==null||!source(d,f.x)||f.attached()&&f.x.t==t&&amount==.6;
    }
    private static boolean executeSpearDamage(Flight f,DamageSource d,BooleanSupplier original){
        var old=f.source;f.source=d;try{return original.getAsBoolean();}finally{f.source=old;}
    }
    private static void observe(Entity actor,java.util.function.Predicate<Lease> condition){
        var now=ACTIVE.get();if(now!=null&&condition.test(now))now.revoked=true;
        ScopedLuminSword.invalidate(actor,condition);
        for(var x:LOCKS.values())if(x.w==actor.level()&&condition.test(x))x.revoked=true;
        for(var weak:RAINING.values()){var x=weak.get();if(x!=null&&x.w==actor.level()&&condition.test(x))x.revoked=true;}
        for(var f:SPEARS.values())if(f.x.w==actor.level()&&condition.test(f.x))f.x.revoked=true;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled()||!(e.getEntity().level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        var who=e.getEntity();var next=e.getNewAboutToBeSetTarget();
        observe(who,x->who==x.a&&next!=x.t||who==x.t&&next!=x.a&&(!x.dropping||next!=null));
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        if(e.getLevel() instanceof ServerLevel w&&w.getServer().isSameThread()){
            var who=e.getEntity();observe(who,x->who==x.a||who==x.t);
        }
    }
    static void tick(net.neoforged.neoforge.event.tick.ServerTickEvent.Post e){
        for(var x:new ArrayList<>(LOCKS.values()))if(x.w.getServer()==e.getServer()&&!x.open())releaseLock(x);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var x:new ArrayList<>(LOCKS.values()))if(x.w.getServer()==e.getServer())releaseLock(x);
        RAINING.keySet().removeIf(a->a.level().getServer()==e.getServer());
        for(var e0:new ArrayList<>(SPEARS.entrySet()))if(e0.getValue().x.w.getServer()==e.getServer()){
            e0.getValue().x.revoked=true;SPEARS.remove(e0.getKey());
        }
        CASTING_SPEARS.keySet().removeIf(a->a.level().getServer()==e.getServer());
        STEP_RETRY.keySet().removeIf(a->a.level().getServer()==e.getServer());
        ScopedLuminSword.stopped(e.getServer());
    }
}
