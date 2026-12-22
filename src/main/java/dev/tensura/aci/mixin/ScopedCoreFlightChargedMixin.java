package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChargedFlight;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(targets=ScopedChargedFlight.NATIVE,remap=false)
abstract class ScopedCoreFlightChargedMixin implements ScopedChargedFlight.Hook {
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$enter(ManasSkillInstance i,LivingEntity a,int tick,int mode,CallbackInfoReturnable<Boolean> result){
        if(!ScopedChargedFlight.enter(a,i,tick,mode))result.setReturnValue(false);
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeFee(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> pay){
        return ScopedChargedFlight.debit(a,i,mode,()->pay.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/battlewill/utility/AirFlightArt;pushForwardAtStaticSpeed(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void aci$nativePush(LivingEntity a,float force,Operation<Void> push){
        ScopedChargedFlight.push(a,force,()->push.call(a,force));
    }
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$exactSlow(LivingEntity a,MobEffectInstance effect,Operation<Boolean> install){
        return ScopedChargedFlight.slow(a,effect,()->install.call(a,effect));
    }
}
