package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.WitherPulseScope;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="net.minecraft.world.effect.WitherMobEffect",remap=false)
abstract class WitherNativeHurtMixin {
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$gateNativeHurt(LivingEntity victim,DamageSource source,float amount,Operation<Boolean> original){
        // Keep the exact cached vanilla source and original return/decay semantics.
        return WitherPulseScope.mayHurt(victim,source,amount)&&original.call(victim,source,amount);
    }
}
