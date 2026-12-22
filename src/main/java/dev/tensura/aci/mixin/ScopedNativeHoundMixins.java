package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedNativeHound;
import io.github.manasmods.tensura.entity.monster.HoundDogEntity;
import io.github.manasmods.tensura.entity.template.TensuraTamableEntity;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

public interface ScopedNativeHoundMixins {
    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.ai.behaviour.attack.SpittingRangedMonsterAttack",remap=false)
    abstract class Windup {
        @Shadow private LivingEntity target;
        @WrapMethod(method="start(Lnet/minecraft/world/entity/LivingEntity;)V")
        private void aci$captureActualHoundWindup(LivingEntity a,Operation<Void> stock){
            ScopedNativeHound.started(this,a,target,()->stock.call(a));
        }
        @WrapMethod(method="stop(Lnet/minecraft/world/entity/LivingEntity;)V")
        private void aci$clearActualHoundWindup(LivingEntity a,Operation<Void> stock){
            try{stock.call(a);}finally{ScopedNativeHound.stopped(this,a);}
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.monster.HoundDogEntity",remap=false)
    abstract class Body {
        @Unique private static final String BITE="doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z";
        @WrapOperation(method="lambda$getFightTasks$5",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/monster/HoundDogEntity;performRangedAttack(Lnet/minecraft/world/entity/LivingEntity;DD)V"))
        private static void aci$actualHoundMouthOffsets(HoundDogEntity a,LivingEntity t,double xz,double y,Operation<Void> stock){
            ScopedNativeHound.fire(a,t,xz,y,()->stock.call(a,t,xz,y));
        }

        @WrapOperation(method="impactEffect",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
        private <T extends Entity> List<T> aci$realWholeHoundRoster(Level w,Class<T> type,AABB box,Predicate<? super T> filter,Operation<List<T>> stock){
            return ScopedNativeHound.roster((HoundDogEntity)(Object)this,w,type,box,()->stock.call(w,type,box,filter));
        }

        @WrapOperation(method="impactEffect",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$actualTrailFatalPoison(LivingEntity t,MobEffectInstance e,Entity source,Operation<Boolean> stock){
            return ScopedNativeHound.trailPoison((HoundDogEntity)(Object)this,t,e,source,()->stock.call(t,e,source));
        }

        @Inject(method="spitHit",at=@At("HEAD"),cancellable=true,require=1)
        private void aci$onlyRealHoundSpitContact(LivingEntity t,CallbackInfo cb){
            if(!ScopedNativeHound.enter((HoundDogEntity)(Object)this,t))cb.cancel();
        }

        @WrapOperation(method="spitHit",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$realHoundSpitDamage(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedNativeHound.spitDamage((HoundDogEntity)(Object)this,t,d,amount,()->stock.call(t,d,amount));
        }

        @WrapMethod(method=BITE)
        private boolean aci$originalHoundBiteOnly(Entity t,Operation<Boolean> stock){
            return ScopedNativeHound.bite((HoundDogEntity)(Object)this,t,()->stock.call(t));
        }

        @WrapOperation(method=BITE,require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/template/TensuraTamableEntity;doHurtTarget(Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$observeActualHoundBite(TensuraTamableEntity a,Entity t,Operation<Boolean> stock){
            return ScopedNativeHound.biteContact((HoundDogEntity)(Object)this,t,()->stock.call(a,t));
        }

        @WrapOperation(method=BITE,require=2,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
        private boolean aci$preserveNativeHoundBitePoison(LivingEntity t,MobEffectInstance e,Entity source,Operation<Boolean> stock){
            return ScopedNativeHound.bitePoison((HoundDogEntity)(Object)this,t,e,source,()->stock.call(t,e,source));
        }

        @WrapOperation(method=BITE,require=2,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/entity/monster/HoundDogEntity;heal(F)V"))
        private void aci$realHoundHeal(HoundDogEntity a,float amount,Operation<Void> stock){
            ScopedNativeHound.heal(a,amount,()->stock.call(a,amount));
        }
    }

    @Pseudo @Mixin(targets="io.github.manasmods.tensura.effect.FatalPoisonEffect",remap=false)
    abstract class FatalTick {
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$preserveNativeActorlessFatal(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock){
            return ScopedNativeHound.pulse(true,t,d,amount,()->dev.tensura.aci.ScopedNativeAquaFrog.pulse(t,d,amount,()->stock.call(t,d,amount)));
        }
    }

    @Pseudo @Mixin(targets="net.minecraft.world.effect.PoisonMobEffect",remap=false)
    abstract class PoisonTick {
        @WrapOperation(method="applyEffectTick",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
        private boolean aci$preserveNativeActorlessPoison(LivingEntity t,DamageSource d,float amount,Operation<Boolean> stock){
            return dev.tensura.aci.ScopedAscensionVenom.pulse(t,d,amount,()->ScopedNativeHound.pulse(false,t,d,amount,()->stock.call(t,d,amount)));
        }
    }

    @Mixin(value=LivingEntity.class,remap=false)
    abstract class Commit {
        @Unique private static final String ADD="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z";
        @Unique private static final String HEAL="heal(F)V";

        @Inject(method=ADD,require=1,at=@At(value="INVOKE",target="Ljava/util/Map;put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"),cancellable=true)
        private void aci$commitExactHoundEffectAfterNativeEvents(MobEffectInstance e,Entity source,CallbackInfoReturnable<Boolean> cb){
            if(!ScopedNativeHound.statusPut((LivingEntity)(Object)this,e)||!dev.tensura.aci.ScopedNativeAquaFrog.statusPut((LivingEntity)(Object)this,e))cb.setReturnValue(false);
        }

        @WrapMethod(method=HEAL)
        private void aci$exactHoundHealReceipt(float amount,Operation<Void> stock){
            ScopedNativeHound.healBody((LivingEntity)(Object)this,amount,()->stock.call(amount));
        }

        @WrapOperation(method=HEAL,require=1,at=@At(value="INVOKE",target=
            "Lnet/neoforged/neoforge/event/EventHooks;onLivingHeal(Lnet/minecraft/world/entity/LivingEntity;F)F"))
        private float aci$honorRealHoundHealCallbacks(LivingEntity a,float amount,Operation<Float> stock){
            return ScopedNativeHound.healEvent(a,amount,()->stock.call(a,amount));
        }

        @WrapOperation(method=HEAL,require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
        private void aci$commitActualMeasuredOwnHealth(LivingEntity a,float value,Operation<Void> stock){
            ScopedNativeHound.healWrite(a,value,()->stock.call(a,value));
        }
    }
}
