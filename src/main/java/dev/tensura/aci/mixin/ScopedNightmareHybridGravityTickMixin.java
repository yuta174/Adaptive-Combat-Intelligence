package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import dev.tensura.aci.ScopedNightmareHybridStatus;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.effect.HeavyGravityEffect",remap=false)
abstract class ScopedNightmareHybridGravityTickMixin {
    @Inject(method="applyEffectTick",at=@At("HEAD"),require=1)
    private void aci$snapshot(LivingEntity t,int strength,CallbackInfoReturnable<Boolean> cir,
            @Share("aci$gravityStatus") LocalRef<ScopedNightmareHybridStatus.Mark> ref){
        ref.set(ScopedNightmareHybridStatus.capture(t,t.getEffect(NightmareMobEffects.HEAVY_GRAVITY)));
    }
    @Inject(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"),
        cancellable=true,require=1)
    private void aci$lastNativeMotionGate(LivingEntity t,int strength,CallbackInfoReturnable<Boolean> cir,
            @Share("aci$gravityStatus") LocalRef<ScopedNightmareHybridStatus.Mark> ref){
        if(!ScopedNightmareHybridStatus.mayTick(ref.get(),t))cir.setReturnValue(true);
    }
}
