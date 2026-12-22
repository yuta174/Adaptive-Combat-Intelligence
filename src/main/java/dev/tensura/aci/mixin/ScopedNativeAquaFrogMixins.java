package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeAquaFrog;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitEvent;
import io.github.manasmods.manascore.skill.api.EntityEvents.ProjectileHitResult;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.entity.TensuraProjectile;
import io.github.manasmods.tensura.entity.monster.AquaFrogEntity;
import io.github.manasmods.tensura.entity.projectile.TensuraFlyingProjectile;
import io.github.manasmods.tensura.entity.projectile.magic.WaterBallProjectile;
import io.github.manasmods.tensura.entity.template.TensuraRideableEntity;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

public interface ScopedNativeAquaFrogMixins {
    @Mixin(value=AquaFrogEntity.class,remap=false)
    abstract class Frog {
        @Unique private static final String ACT="Lio/github/manasmods/tensura/entity/monster/AquaFrogEntity;";
        @Unique private static final String BITE="doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z";
        @Unique private static final String HURT="hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z";
        @Unique private static final String ADD="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z";
        @WrapOperation(method="lambda$getFightTasks$12",require=1,at=@At(value="INVOKE",target=ACT+"poisonSpit()V"))
        private static void aci$owNativeFrogSpit(AquaFrogEntity a,Operation<Void> stock,AquaFrogEntity owner,LivingEntity t){
            if(a==owner)ScopedNativeAquaFrog.fire(a,t,()->stock.call(a));
        }
        @WrapMethod(method="poisonSpit()V")
        private void aci$noOutOfBandPrivateSpit(Operation<Void> stock){
            if(ScopedNativeAquaFrog.nativeSpit((AquaFrogEntity)(Object)this))stock.call();
        }
        @WrapOperation(method="poisonSpit",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$attestNativePoisonBall(Level w,Entity p,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.spawn((AquaFrogEntity)(Object)this,w,p,()->stock.call(w,p));
        }
        @WrapMethod(method=BITE)
        private boolean aci$trueFrogBite(Entity victim,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.bite((AquaFrogEntity)(Object)this,victim,()->stock.call(victim));
        }
        @WrapOperation(method=BITE,require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/template/TensuraRideableEntity;doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$measureFrogBite(TensuraRideableEntity a,Entity t,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.biteContact((AquaFrogEntity)(Object)this,t,()->stock.call(a,t));
        }
        @WrapOperation(method=BITE,require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$nativeContactFrogPoison(LivingEntity t,MobEffectInstance e,UUID actor,ManasSkill skill,int mode,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.contactPoison((AquaFrogEntity)(Object)this,t,e,actor,skill,mode,true,()->stock.call(t,e,actor,skill,mode));
        }
        @WrapMethod(method=HURT)
        private boolean aci$admitTrueIncomingFrogContact(DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.defend((AquaFrogEntity)(Object)this,d,amount,()->stock.call(d,amount));
        }
        @WrapOperation(method=HURT,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/template/TensuraRideableEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$recordActualOriginalIncoming(TensuraRideableEntity a,DamageSource source,float amount,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.trueIntake((AquaFrogEntity)(Object)this,source,amount,()->stock.call(a,source,amount));
        }
        @WrapOperation(method=HURT,require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$nativeFrogCounterPoison(LivingEntity t,MobEffectInstance e,UUID actor,ManasSkill skill,int mode,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.contactPoison((AquaFrogEntity)(Object)this,t,e,actor,skill,mode,false,()->stock.call(t,e,actor,skill,mode));
        }
    }
    @Mixin(value=TensuraFlyingProjectile.class,remap=false)
    abstract class Flight {
        @WrapMethod(method="tick()V")
        private void aci$trackNativeFrogFlight(Operation<Void> stock){
            ScopedNativeAquaFrog.flight((TensuraFlyingProjectile)(Object)this,()->stock.call());
        }
        @WrapMethod(method="tickHandler()V")
        private void aci$nativeFrogTrajectory(Operation<Void> stock){
            ScopedNativeAquaFrog.trajectory((TensuraFlyingProjectile)(Object)this,()->stock.call());
        }
        @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntities(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private List<Entity> aci$retainFullScopedNativeContactRoster(Level world,Entity p,AABB box,Predicate<? super Entity> nativeFilter,Operation<List<Entity>> stock){
            return ScopedNativeAquaFrog.collisions(world,p,box,()->stock.call(world,p,box,nativeFilter));
        }
        @WrapOperation(method="tickHandler",require=2,at=@At(value="INVOKE",
            target="Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitEvent;hit(Lnet/minecraft/world/phys/HitResult;Lnet/minecraft/world/entity/projectile/Projectile;Lio/github/manasmods/manascore/network/api/util/Changeable;Lio/github/manasmods/manascore/network/api/util/Changeable;)V"))
        private void aci$verifyFrogNativeHitListener(ProjectileHitEvent event,HitResult h,Projectile p,
                Changeable<ProjectileDeflection> deflect,Changeable<ProjectileHitResult> r,Operation<Void> stock){
            ScopedNativeAquaFrog.nativeEvent(p,h,()->stock.call(event,h,p,deflect,r),()->deflect.get()==ProjectileDeflection.NONE);
        }
        @WrapMethod(method="onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;Lio/github/manasmods/manascore/skill/api/EntityEvents$ProjectileHitResult;)V")
        private void aci$atTrueFrogContact(EntityHitResult h,ProjectileHitResult r,Operation<Void> stock){
            ScopedNativeAquaFrog.contact((TensuraFlyingProjectile)(Object)this,h,r,()->stock.call(h,r));
        }
        @WrapOperation(method={"applyHitEntity","applyBlockHitPost"},require=2,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;discard()V"))
        private void aci$keepNativeFrogTerminalTick(TensuraFlyingProjectile p,Operation<Void> stock){
            ScopedNativeAquaFrog.nativeDiscard(p,()->stock.call(p));
        }
        @WrapOperation(method="tickHandler",require=1,at=@At(value="INVOKE",
            target="Lio/github/manasmods/tensura/entity/projectile/TensuraFlyingProjectile;checkInsideBlocks()V"))
        private void aci$nativeFrogInertBlockOverlap(TensuraFlyingProjectile p,Operation<Void> stock){
            ScopedNativeAquaFrog.insideBlocks(p,()->stock.call(p));
        }
    }
    @Mixin(value=WaterBallProjectile.class,remap=false)
    abstract class WaterTerminal {
        @WrapMethod(method="onHitBlock(Lnet/minecraft/world/phys/BlockHitResult;)V")
        private void aci$nativeEmptyExtinguishBranch(BlockHitResult h,Operation<Void> stock){
            ScopedNativeAquaFrog.terminal((WaterBallProjectile)(Object)this,h,()->stock.call(h));
        }
    }
    @Mixin(value=TensuraProjectile.class,remap=false)
    abstract class EffectEgress {
        @Unique private static final String ADD="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z";
        @WrapOperation(method="tick",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/TensuraProjectile;remove()V"))
        private void aci$permitExactInheritedFrogExpiry(TensuraProjectile p,Operation<Void> stock){
            ScopedNativeAquaFrog.nativeExpiry(p,()->stock.call(p));
        }
        @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$originalFrogElementalContact(Entity t,DamageSource d,float a,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.waterHit((TensuraProjectile)(Object)this,t,d,a,()->stock.call(t,d,a));
        }
        @WrapOperation(method="applyEffectAround",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$actualFrogMovingRoster(Level w,Class<T> type,AABB box,Predicate<? super T> predicate,Operation<List<T>> stock){
            return ScopedNativeAquaFrog.roster((TensuraProjectile)(Object)this,w,type,box,()->stock.call(w,type,box,predicate));
        }
        @WrapOperation(method="applyEffectAround",require=1,at=@At(value="INVOKE",
            target="Lnet/minecraft/world/entity/LivingEntity;setLastHurtByMob(Lnet/minecraft/world/entity/LivingEntity;)V"))
        private void aci$preserveNativeFrogPoisonAggro(LivingEntity t,LivingEntity a,Operation<Void> stock){
            ScopedNativeAquaFrog.aggro((TensuraProjectile)(Object)this,t,a,()->stock.call(t,a));
        }
        @WrapOperation(method="applyEffectAround",require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$nativeFrogMovingFatalPoison(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int m,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.waterPoison((TensuraProjectile)(Object)this,t,e,source,skill,m,true,()->stock.call(t,e,source,skill,m));
        }
        @WrapOperation(method="applyMobEffects",require=1,at=@At(value="INVOKE",target=ADD))
        private boolean aci$nativeFrogContactFatalPoison(LivingEntity t,MobEffectInstance e,Entity source,ManasSkill skill,int m,Operation<Boolean> stock){
            return ScopedNativeAquaFrog.waterPoison((TensuraProjectile)(Object)this,t,e,source,skill,m,false,()->stock.call(t,e,source,skill,m));
        }
    }
}
