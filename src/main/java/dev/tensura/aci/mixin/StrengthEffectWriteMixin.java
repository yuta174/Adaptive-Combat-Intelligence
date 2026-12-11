package dev.tensura.aci.mixin;

import dev.tensura.aci.StrengthPress;
import dev.tensura.aci.NativeSelfEffectPress;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=LivingEntity.class,remap=false)
abstract class StrengthEffectWriteMixin {
    @Inject(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at=@At(value="INVOKE",target="Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;",shift=At.Shift.AFTER),
        cancellable=true)
    private void aci$guardNativeStrength(MobEffectInstance instance,Entity source,CallbackInfoReturnable<Boolean> cir){
        if(!StrengthPress.allowWrite((LivingEntity)(Object)this,instance,source)||!NativeSelfEffectPress.allowWrite((LivingEntity)(Object)this,instance,source))cir.setReturnValue(false);
    }
}
