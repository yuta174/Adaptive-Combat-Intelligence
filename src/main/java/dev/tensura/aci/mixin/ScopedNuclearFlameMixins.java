package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.entity.projectile.NuclearFlameProjectile;
import com.github.hvnbael.trnightmare.entity.mysticism.NuclearFlameEffectEntity;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedNuclearFlame;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.*;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

public final class ScopedNuclearFlameMixins {
    private static final String I="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;",
        MANAS="Lio/github/manasmods/manascore/skill/api/ManasSkill;",
        L="Lnet/minecraft/world/entity/LivingEntity;",E="Lnet/minecraft/world/entity/Entity;",
        W="Lnet/minecraft/server/level/ServerLevel;",LV="Lnet/minecraft/world/level/Level;",
        D="Lnet/minecraft/world/damagesource/DamageSource;",
        P="Lcom/github/hvnbael/trnightmare/entity/projectile/NuclearFlameProjectile;",
        A="Lnet/minecraft/world/phys/AABB;",F="Ljava/util/function/Predicate;";
    @Pseudo @Mixin(targets=ScopedNuclearFlame.SKILL,remap=false)
    abstract static class Spell implements ScopedNuclearFlame.Woven{
        @WrapOperation(method={"getMagiculeCost","onHeld","onRelease"},at=@At(value="INVOKE",
            target=I+"getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"),require=4)
        private CompoundTag aci$exactPrivateStockCharge(ManasSkillInstance i,Operation<CompoundTag> stock){
            return ScopedNuclearFlame.customTag(i,()->stock.call(i));
        }
        @WrapMethod(method="onRelease")
        private void aci$twoNativeReleases(ManasSkillInstance i,LivingEntity a,int age,int k,int mode,Operation<Void> stock){
            ScopedNuclearFlame.providerRelease(i,a,age,k,mode,()->stock.call(i,a,age,k,mode));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy("+L+I+"I)Z"),require=1)
        private boolean aci$singlePaidInitialLaunch(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> stock){
            return ScopedNuclearFlame.pay(a,i,m,()->stock.call(a,i,m));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=W+"addFreshEntity("+E+")Z"),require=1)
        private boolean aci$stockPaidProjectile(ServerLevel w,Entity e,Operation<Boolean> stock){
            return ScopedNuclearFlame.spawnParent(w,e,()->stock.call(w,e));
        }
        @WrapOperation(method="onRelease",at=@At(value="INVOKE",target=P+"detonate("+D+")V"),require=1)
        private void aci$stockEarlyManualDetonation(NuclearFlameProjectile b,DamageSource d,Operation<Void> stock){
            ScopedNuclearFlame.detonate(b,d,()->stock.call(b,d));
        }
    }
    @Mixin(value=SkillStorage.class,remap=false)
    abstract static class Inputs{
        @WrapOperation(method={"startHoldSkill("+I+"II)Z","handleSkillRelease"},at=@At(value="INVOKE",
            target=I+"canActivateSkill("+L+"I)Z"),require=2)
        private boolean aci$neverEvaluateRewrittenInstance(ManasSkillInstance i,LivingEntity a,int m,Operation<Boolean> stock){
            return ScopedNuclearFlame.canActivate(i,a,m,()->stock.call(i,a,m));
        }
        @WrapOperation(method="startHoldSkill("+I+"II)Z",at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/impl/TickingSkill;addTickingSkill("+L+MANAS+"II)V"),require=1)
        private void aci$genuineKeyRecord(LivingEntity a,ManasSkill skill,int m,int k,Operation<Void> stock){
            ScopedNuclearFlame.registerInput(a,skill,m,k,()->stock.call(a,skill,m,k));
        }
    }
    @Pseudo @Mixin(targets=ScopedNuclearFlame.SHOT,remap=false)
    abstract static class Parent{
        @WrapMethod(method="tick")
        private void aci$oneActualNativeFlight(Operation<Void> stock){
            ScopedNuclearFlame.fly((NuclearFlameProjectile)(Object)this,()->stock.call());
        }
        @WrapMethod(method="onHitEntity")
        private void aci$noExternalEntityImpact(EntityHitResult hit,Operation<Void> stock){
            if(!ScopedNuclearFlame.ownedParent((Entity)(Object)this))stock.call(hit);
        }
        @WrapMethod(method="onHitBlock")
        private void aci$noExternalBlockImpact(BlockHitResult hit,Operation<Void> stock){
            if(!ScopedNuclearFlame.ownedParent((Entity)(Object)this))stock.call(hit);
        }
        @WrapMethod(method="spawnEffectEntity")
        private void aci$manualChildOnly(DamageSource d,Operation<Void> stock){
            ScopedNuclearFlame.effect((NuclearFlameProjectile)(Object)this,d,()->stock.call(d));
        }
        @WrapOperation(method="spawnEffectEntity",at=@At(value="INVOKE",target=LV+"addFreshEntity("+E+")Z"),require=1)
        private boolean aci$exactNativeChild(Level w,Entity e,Operation<Boolean> stock){
            return ScopedNuclearFlame.spawnChild((NuclearFlameProjectile)(Object)this,w,e,()->stock.call(w,e));
        }
    }
    @Pseudo @Mixin(targets=ScopedNuclearFlame.CHILD,remap=false)
    abstract static class Child implements ScopedNuclearFlame.EffectState{
        @Accessor("owner") public abstract LivingEntity aci$owner();
        @Accessor("damageSource") public abstract DamageSource aci$source();
        @Accessor("storedDamage") public abstract float aci$damage();
        @Accessor("explosionRadius") public abstract float aci$radius();
        @Accessor("lifeTicks") public abstract int aci$life();
        @Accessor("hasDamaged") public abstract boolean aci$didPulse();
        @WrapMethod(method="tick")
        private void aci$originalChildLease(Operation<Void> stock){
            ScopedNuclearFlame.childTick((NuclearFlameEffectEntity)(Object)this,()->stock.call());
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",
            target=LV+"getEntitiesOfClass(Ljava/lang/Class;"+A+F+")Ljava/util/List;"),require=1)
        private <T extends LivingEntity> List<T> aci$nativeOriginalRoster(Level w,Class<T> c,AABB box,Predicate<? super T> p,Operation<List<T>> stock){
            return ScopedNuclearFlame.recipients((NuclearFlameEffectEntity)(Object)this,w,box,stock.call(w,c,box,p));
        }
        @WrapOperation(method="tick",at=@At(value="INVOKE",target=L+"hurt("+D+"F)Z"),require=1)
        private boolean aci$nativeOriginalOnly(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedNuclearFlame.hurt((NuclearFlameEffectEntity)(Object)this,t,d,amount,()->stock.call(t,d,amount));
        }
    }
    @Mixin(value=TensuraFlyingProjectile.class,remap=false)
    abstract static class NativeFlight{
        @WrapMethod(method="onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)V")
        private void aci$noBaseBroadEntityImpact(EntityHitResult hit,EntityEvents.ProjectileHitResult result,Operation<Void> stock){
            if(!ScopedNuclearFlame.ownedParent((Entity)(Object)this))stock.call(hit,result);
        }
        @WrapMethod(method="onExplosion")
        private void aci$noBaseBroadExplosion(double x,double y,double z,Operation<Void> stock){
            if(!ScopedNuclearFlame.ownedParent((Entity)(Object)this))stock.call(x,y,z);
        }
        @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target=LV+"getEntities("+E+A+F+")Ljava/util/List;"),require=1)
        private List<Entity> aci$noImpactContinuation(Level w,Entity body,AABB box,Predicate<? super Entity> p,Operation<List<Entity>> stock){
            return ScopedNuclearFlame.flightEntities(body,w,box,()->stock.call(w,body,box,p));
        }
        @WrapOperation(method="tickHandler",at=@At(value="INVOKE",target=LV+"clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"),require=1)
        private BlockHitResult aci$noBlockImpactContinuation(Level w,ClipContext c,Operation<BlockHitResult> stock){
            return ScopedNuclearFlame.flightClip((TensuraFlyingProjectile)(Object)this,w,c,()->stock.call(w,c));
        }
    }
    @Mixin(value=Projectile.class,remap=false)
    abstract static class Egress{
        @WrapOperation(method="tick",at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/projectile/Projectile;gameEvent(Lnet/minecraft/core/Holder;"+E+")V"),require=1)
        private void aci$scopedShotNoOtherBlockReceivers(Projectile b,Holder<GameEvent> event,Entity actor,Operation<Void> stock){
            if(!ScopedNuclearFlame.ownedParent(b))stock.call(b,event,actor);
        }
    }
    @Mixin(value=Entity.class,remap=false)
    abstract static class Save{
        @WrapMethod(method={"save","saveAsPassenger"})
        private boolean aci$neverPersistOwnedFlame(CompoundTag n,Operation<Boolean> stock){
            return !ScopedNuclearFlame.ownedBody((Entity)(Object)this)&&stock.call(n);
        }
    }
}

