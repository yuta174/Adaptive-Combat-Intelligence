package dev.tensura.aci;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareWoodMagicConfig;
import dev.tensura.aci.mixin.ScopedWoodFieldsState;
import dev.tensura.aci.mixin.ScopedWoodForestState;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.magic.Magic;
import io.github.manasmods.tensura.damage.TensuraDamageSource;
import io.github.manasmods.tensura.damage.TensuraDamageTypes;
import io.github.manasmods.tensura.entity.monster.GoblinEntity;
import io.github.manasmods.tensura.registry.attribute.TensuraAttributes;
import io.github.manasmods.tensura.storage.TensuraStorages;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import java.util.*;
import java.util.function.*;
import net.minecraft.commands.arguments.EntityAnchorArgument.Anchor;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.*;

public enum ScopedWoodFields implements AciApi.Adapter {
    INPUT;
    public static final String MISC="com.github.hvnbael.trnightmare.ability.magic.earth.wood.";
    public static final String ROOT=MISC+"RootLanceMagic", FOREST=MISC+"DeepForestMagic";
    private static final class Install { static final boolean PIN=OfflinePackProjectileProfile.matchesManifest("/aci/profiles/grimoire-250.sha256",11); }
    private enum Lane{
        LANCE("root_lance","RootLanceMagic",10,800,3,10,20),
        FOREST("deep_forest_emergence","DeepForestMagic",60,63000,60,18,245);
        final ResourceLocation id;final String clazz;final int cast,mp,cd,range,life;
        Lane(String name,String clazz,int cast,int mp,int cd,int range,int life){
            id=ResourceLocation.fromNamespaceAndPath("trnightmare",name);this.clazz=MISC+clazz;
            this.cast=cast;this.mp=mp;this.cd=cd;this.range=range;this.life=life;
        }
    }
    public interface Center { Vec3 aci$center(); }
    public static boolean noCarrier(LivingEntity a,BooleanSupplier original){
        var x=CAST.get();if(x!=null&&x.a==a)throw new Declined();return original.getAsBoolean();
    }
    public interface Carrier{
        LivingEntity aci$actor();ServerLevel aci$world();DamageSource aci$source();
    }
    private static final Map<Object,Lease> RECORDS=new WeakHashMap<>();
    private static final Map<DamageSource,Lease> SOURCES=new WeakHashMap<>();
    private static final ThreadLocal<Lease> CAST=new ThreadLocal<>(), IMPACT=new ThreadLocal<>(), SPLIT=new ThreadLocal<>();
    private static final class Declined extends RuntimeException{Declined(){super(null,null,false,false);}}
    private static final class Lease{
        final Mob a,t;final ManasSkillInstance i;final Lane lane;final int slot;final ServerLevel w;final long born;
        boolean attempted,paid,entered,inserted,armed,revoked;
        int hits;boolean observed;
        Lease(Mob a,Mob t,ManasSkillInstance i,Lane lane,int slot){
            this.a=a;this.t=t;this.i=i;this.lane=lane;this.slot=slot;this.w=(ServerLevel)a.level();born=w.getGameTime();
        }
        boolean live(){long age=w.getGameTime()-born;return !revoked&&age>=0&&age<=lane.life&&ScopedWoodFields.live(a,t,i,lane);}
        boolean input(){
            var slots=TensuraStorages.getAbilityFrom(a);
            return live()&&slots!=null&&slots.isAbilityInActivePreset(slot,i.getSkill(),0);
        }
    }
    private static boolean enabled(){return Settings.enabled&&Install.PIN&&Settings.verifiedDefaults&&Settings.nightmaresMagic&&Settings.scopedWoodFields
            &&!Settings.legacyNativeAdapters&&VerifiedLanes.pinnedCore()&&StockCastOwnership.pinnedPair();}
    private static Lane lane(ManasSkillInstance i){
        if(!enabled()||i==null||!(i.getSkill() instanceof Magic)||i.getModes()!=1)return null;
        for(var r:Lane.values())if(r.id.equals(i.getSkillId())&&r.clazz.equals(i.getSkill().getClass().getName()))return r;
        return null;
    }
    private static boolean loaded(ServerLevel w,Vec3 q,double r){
        if(q==null||!Double.isFinite(q.x+q.y+q.z))return false;
        var box=new AABB(q,q).inflate(r);return w.getWorldBorder().isWithinBounds(box)
            &&w.hasChunksAt(BlockPos.containing(box.minX,box.minY,box.minZ),BlockPos.containing(box.maxX,box.maxY,box.maxZ));
    }
    private static boolean config(Mob a,ManasSkillInstance i,Lane r){
        try{
            if(!(i.getSkill() instanceof Magic s)||s.getCastingTime(i,a)!=r.cast||s.getMagiculeCost(a,i,0)!=r.mp
                ||s.getAuraCost(a,i,0)!=0D)return false;
            var cfg=NightmareWoodMagicConfig.get();
            if(cfg==null)return false;
            if(r==Lane.LANCE){
                var c=cfg.RootLance;
                return c!=null&&c.length==12D&&c.rootInterval==1&&c.damage==75.94f&&c.hitRadius==1.1D
                    &&c.knockUp==.45D&&c.maxHitsPerTarget==2&&c.aimRange==24D&&c.cooldown==3;
            }
            var c=cfg.DeepForest;
            return c!=null&&c.durationTicks==240&&c.aimRange==40D&&c.radius==14D&&c.damagePerSecond==30f
                &&c.slowAmplifier==2&&c.cooldown==60;
        }catch(RuntimeException|LinkageError disabled){return false;}
    }
    private static boolean live(Mob a,LivingEntity t,ManasSkillInstance i,Lane r){
        if(r==null||lane(i)!=r||a.getClass()!=GoblinEntity.class||t==null||t.getClass()!=Zombie.class
            ||!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread()||w.getEntity(a.getUUID())!=a||w.getEntity(t.getUUID())!=t
            ||t.level()!=w||(a.getTarget()!=t||((Mob)t).getTarget()!=a)||!Combat.eligibleBaseDelayedAttack(a,t)
            ||!Combat.ordinaryMovementMob(a)||StockCastOwnership.blocksAci(a)||!NativeOwnership.confirmedUnowned(a)
            ||!NativeOwnership.confirmedUnowned(t)||!NativeOwnership.singleOwnerLane(a,t,null)||SerpentLance.summoned(a)||SerpentLance.summoned((Mob)t)
            ||a.isBaby()||t.isBaby()||a.isNoAi()||((Mob)t).isNoAi()||a.isSleeping()||a.isPassenger()||a.isVehicle()||a.isUsingItem()
            ||a.isShiftKeyDown()||a.isInWaterOrBubble()||t.isInvulnerable()||!t.isPickable()||!t.onGround()||!a.hasLineOfSight(t)
            ||a.distanceToSqr(t)>r.range*r.range||w.getNearestPlayer(a,48)!=null||w.getNearestPlayer(t,48)!=null
            ||!loaded(w,a.getEyePosition(),r==Lane.FOREST?42:26)||!loaded(w,t.position(),r==Lane.FOREST?16:5)
            ||i.isTemporarySkill()||i.shouldRemove()||i.isToggled()||i.isMastered(a)||!Double.isFinite(i.getMastery())||i.getMastery()<0
            ||!i.canInteractSkill(a)||!config(a,i,r))return false;
        var s=SkillAPI.getSkillsFrom(a);return s!=null&&s.getSkill(r.id).orElse(null)==i;
    }
    private static boolean vacant(Mob a){

        for(var p:ScopedWoodFieldsState.aci$roots())if(!(p instanceof Carrier c)||c.aci$actor()==a)return false;
        for(var p:ScopedWoodForestState.aci$forests())if(!(p instanceof Carrier c)||c.aci$actor()==a)return false;
        return true;
    }
    private static boolean budget(Mob a,ManasSkillInstance i,Lane r){
        var x=TensuraStorages.getExistenceFrom(a);if(x==null||!a.getAttributes().hasAttribute(TensuraAttributes.MAX_MAGICULE))return false;
        double cap=a.getAttributeValue(TensuraAttributes.MAX_MAGICULE);
        return Double.isFinite(cap)&&cap>0&&Double.isFinite(x.getAura())&&Double.isFinite(x.getMagicule())
            &&x.getMagicule()>=r.mp+Math.max(1D,cap*.1)&&!i.onCoolDown(0)&&i.canActivateSkill(a,0);
    }
    private static boolean ray(Mob a,LivingEntity t,Lane r){
        return ObjectSelectionHelper.getTargetingEntity(LivingEntity.class,a,r==Lane.FOREST?40D:24D,1.5D,true,true,true)==t;
    }
    static ScopedWoodFields adapter(ManasSkillInstance i){return lane(i)==null?null:INPUT;}
    static boolean candidate(Mob a,ManasSkillInstance i){
        var r=lane(i);var t=a.getTarget();return live(a,t,i,r)&&budget(a,i,r)&&vacant(a);
    }
    static boolean aim(Mob a,LivingEntity t,ManasSkillInstance i){
        var r=lane(i);if(a.getTarget()!=t||!candidate(a,i)||r==null)return false;
        a.lookAt(Anchor.EYES,t.getBoundingBox().getCenter());a.setYHeadRot(a.getYRot());return ray(a,t,r);
    }
    public AciApi.Role role(){return AciApi.Role.DAMAGE;}
    public double priority(){return 69;}
    public int mode(){return 0;}
    public int castTicks(Mob a,ManasSkillInstance i){var r=lane(i);return r==null?-1:r.cast;}
    public double range(Mob a,ManasSkillInstance i){var r=lane(i);return r==null?0:r.range;}
    public LivingEntity select(Mob a,ManasSkillInstance i){return a.getTarget();}
    public boolean eligible(Mob a,LivingEntity t,ManasSkillInstance i){return a.getTarget()==t&&candidate(a,i);}
    static boolean release(Mob a,LivingEntity t,ManasSkillInstance i,int slot,Runnable nativeRelease){
        var r=lane(i);if(r==null||CAST.get()!=null||!(t instanceof Mob foe)||!aim(a,t,i))return false;
        var x=new Lease(a,foe,i,r,slot); if(!x.input())return false;
        CAST.set(x);
        try{nativeRelease.run();x.armed=x.paid&&x.entered&&x.inserted&&x.live()&&i.getCoolDown(0)==r.cd;return x.armed;}
        catch(Declined denied){return false;}finally{CAST.remove();if(!x.armed)x.revoked=true;}
    }
    public static boolean debit(LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=CAST.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.attempted||x.i!=i||mode!=0||!x.input()||!budget(x.a,i,x.lane)||!vacant(x.a)||!ray(x.a,x.t,x.lane))return true;
        x.attempted=true;
        var ep=TensuraStorages.getExistenceFrom(a);double mp=ep.getMagicule(),ap=ep.getAura();
        if(original.getAsBoolean())return true;
        x.paid=TensuraStorages.getExistenceFrom(a)==ep&&Math.abs(mp-ep.getMagicule()-x.lane.mp)<1e-6&&ap==ep.getAura();
        return !x.paid;
    }
    public static boolean enter(ServerLevel w,LivingEntity a,ManasSkillInstance i,int mode,BooleanSupplier original){
        var x=CAST.get();if(x==null||x.a!=a)return original.getAsBoolean();
        if(x.w!=w||x.i!=i||mode!=0||!x.paid||x.entered||!x.input()||!vacant(x.a)||!ray(x.a,x.t,x.lane))throw new Declined();
        x.entered=true;boolean accepted=original.getAsBoolean();
        if(!x.inserted)throw new Declined();
        return accepted;
    }
    private static boolean shape(Lease x,DamageSource d){
        return d!=null&&d.is(TensuraDamageTypes.EARTH_ELEMENTAL)&&d.getEntity()==x.a
            &&d instanceof TensuraDamageSource own&&own.tensura$getAbilityInstance()==x.i&&own.tensura$getAbilityMode()==0;
    }
    private static Lease admission(ServerLevel w,LivingEntity a,DamageSource d,Object record,Lane lane){
        var x=CAST.get();if(x==null||x.a!=a)return null;
        if(x.lane!=lane||x.w!=w||!x.paid||!x.entered||x.inserted||!x.input()||!vacant(x.a)||!shape(x,d)||SOURCES.containsKey(d)
          ||!(record instanceof Carrier c)||c.aci$actor()!=a||c.aci$world()!=w||c.aci$source()!=d)throw new Declined();
        return x;
    }

    public static boolean admit(List<?> list,Object record,ServerLevel w,LivingEntity a,DamageSource d,Vec3 center,boolean forest,BooleanSupplier original){
        var x=admission(w,a,d,record,forest?Lane.FOREST:Lane.LANCE);if(x==null)return original.getAsBoolean();
        if(list!=(Object)(forest?ScopedWoodForestState.aci$forests():ScopedWoodFieldsState.aci$roots())
           ||!loaded(w,center,forest?16:15)||!ray(x.a,x.t,x.lane))throw new Declined();
        if(forest&&(Math.abs(center.y-x.t.getY())>1||Math.abs(center.x-x.t.getX())>.2||Math.abs(center.z-x.t.getZ())>.2))
            throw new Declined();
        if(!original.getAsBoolean()||!list.contains(record))throw new Declined();
        SOURCES.put(d,x);RECORDS.put(record,x);x.inserted=true;return true;
    }
    public static void impact(Object owner,Runnable original){
        var x=RECORDS.get(owner);if(x==null){original.run();return;}
        if(!x.armed||!x.live()||IMPACT.get()!=null)return;
        IMPACT.set(x);try{original.run();}finally{IMPACT.remove();}
    }
    public static <T extends Entity> Predicate<? super T> filter(ServerLevel w,AABB box,Predicate<? super T> original){
        var x=IMPACT.get();if(x==null)return original;
        return q->w==x.w&&x.live()&&q==x.t&&box.intersects(q.getBoundingBox())&&original.test(q);
    }
    public static boolean slow(LivingEntity t,MobEffectInstance e,Entity a){
        var x=IMPACT.get();return x==null||x.lane==Lane.FOREST&&t==x.t&&a==x.a&&x.live()
            &&e.is(MobEffects.MOVEMENT_SLOWDOWN)&&e.getAmplifier()==2&&e.getDuration()==30;
    }
    public static boolean knock(LivingEntity t,double force){
        var x=IMPACT.get();return x==null||x.lane==Lane.LANCE&&t==x.t&&x.live()&&force==.45D;
    }
    private static boolean sameSource(Lease x,DamageSource d){
        return d!=null&&d.getEntity()==x.a&&d instanceof TensuraDamageSource s&&s.tensura$getAbilityInstance()==x.i
            &&s.tensura$getAbilityMode()==0&&(d.is(TensuraDamageTypes.EARTH_ELEMENTAL)||d.is(TensuraDamageTypes.MAGIC_GENERIC));
    }
    public static boolean splitNext(Entity t,DamageSource one,DamageSource two){
        var x=SPLIT.get();
        return x==null||!sameSource(x,one)&&!sameSource(x,two)||x.live()&&t==x.t&&sameSource(x,one)&&sameSource(x,two);
    }
    public static boolean damage(LivingEntity t,DamageSource d,float amount,BooleanSupplier original){
        var x=SOURCES.get(d);if(x==null)return original.getAsBoolean();
        if(IMPACT.get()!=x||!x.armed||!x.live()||t!=x.t||!shape(x,d)||SPLIT.get()!=null
           ||amount!=(x.lane==Lane.LANCE?75.94f:30f)||x.hits>=(x.lane==Lane.LANCE?2:13))return false;
        x.hits++;
        float before=t.getHealth(),absorb=t.getAbsorptionAmount();var ep=TensuraStorages.getExistenceFrom(t);
        double spirit=ep==null?0:ep.getSpiritualHealth();boolean ok;
        SPLIT.set(x);
        try{ok=original.getAsBoolean();}finally{SPLIT.remove();}
        if(!x.observed&&(t.getHealth()<before||t.getAbsorptionAmount()<absorb||ep!=null&&ep.getSpiritualHealth()<spirit||!t.isAlive())){
            x.observed=true;Combat.woodFieldOutcome(x.a,t,x.i);
        }
        return ok;
    }
    private static void revoke(Entity a,Predicate<Lease> test){
        if(!(a.level() instanceof ServerLevel w)||!w.getServer().isSameThread())return;
        for(var x:SOURCES.values())if(x.w==w&&test.test(x))x.revoked=true;
        var x=CAST.get();if(x!=null&&x.w==w&&test.test(x))x.revoked=true;
    }
    static void target(net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent e){
        if(e.isCanceled())return;
        var a=e.getEntity();var t=e.getNewAboutToBeSetTarget();revoke(a,x->a==x.a&&t!=x.t||a==x.t&&t!=x.a);
    }
    static void leave(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent e){
        var who=e.getEntity();revoke(who,x->who==x.a||who==x.t);
    }
    static void stopped(net.neoforged.neoforge.event.server.ServerStoppedEvent e){
        for(var x:SOURCES.values())if(x.w.getServer()==e.getServer())x.revoked=true;
    }
}
