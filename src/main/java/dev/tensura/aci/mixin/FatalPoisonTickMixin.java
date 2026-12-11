package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.TouchStatusLease;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="io.github.manasmods.tensura.effect.FatalPoisonEffect",remap=false)
abstract class FatalPoisonTickMixin {
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getEffect(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
    private MobEffectInstance aci$captureExactNativeEffect(LivingEntity victim,Holder<MobEffect> type,Operation<MobEffectInstance> original,
            @Share("aciPulse") LocalRef<TouchStatusLease.Pulse> pulse){
        var effect=original.call(victim,type);
        pulse.set(TouchStatusLease.capture(TouchStatusLease.Kind.FATAL,effect));
        return effect;
    }
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$gate(LivingEntity victim,DamageSource source,float amount,Operation<Boolean> original,
            @Share("aciPulse") LocalRef<TouchStatusLease.Pulse> pulse){
        return TouchStatusLease.mayDamage(pulse.get(),victim,source,amount)&&original.call(victim,source,amount);
    }
}
