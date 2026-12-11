package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.WitherPulseScope;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=MobEffectInstance.class,remap=false)
abstract class WitherDispatchMixin {
    @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffect;applyEffectTick(Lnet/minecraft/world/entity/LivingEntity;I)Z"))
    private boolean aci$scopeExactTick(MobEffect effect,LivingEntity victim,int amplifier,Operation<Boolean> original){
        var instance=(MobEffectInstance)(Object)this;
        if(!instance.is(MobEffects.WITHER))return original.call(effect,victim,amplifier);
        return WitherPulseScope.dispatch(instance,victim,()->original.call(effect,victim,amplifier));
    }
}
