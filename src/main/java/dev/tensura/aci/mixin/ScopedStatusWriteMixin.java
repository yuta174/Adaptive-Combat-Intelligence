package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.SnakeEyeChannel;
import dev.tensura.aci.StickyThreadPress;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedStatusWriteMixin {
    @Inject(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at=@At("HEAD"),cancellable=true)
    private void aci$singleScopedWrite(MobEffectInstance instance,Entity source,CallbackInfoReturnable<Boolean> cir){
        if(!SnakeEyeChannel.enterWrite((LivingEntity)(Object)this,instance,source)||!StickyThreadPress.enterWrite((LivingEntity)(Object)this,instance,source)||!dev.tensura.aci.ScopedCoreClouds.antiWrite((LivingEntity)(Object)this,instance,source))cir.setReturnValue(false);
    }
    @Inject(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at=@At(value="INVOKE",target="Lnet/neoforged/bus/api/IEventBus;post(Lnet/neoforged/bus/api/Event;)Lnet/neoforged/bus/api/Event;",shift=At.Shift.AFTER),
        cancellable=true)
    private void aci$guardScopedAfterCallbacks(MobEffectInstance instance,Entity source,CallbackInfoReturnable<Boolean> cir){
        if(!SnakeEyeChannel.allowWrite((LivingEntity)(Object)this,instance,source)||!StickyThreadPress.allowWrite((LivingEntity)(Object)this,instance,source)||!dev.tensura.aci.ScopedCoreClouds.antiWrite((LivingEntity)(Object)this,instance,source))cir.setReturnValue(false);
    }
    @Inject(method="forceAddEffect",at=@At("HEAD"),cancellable=true)
    private void aci$noForcedThreadReplay(MobEffectInstance instance,Entity source,CallbackInfo ci){
        if(!StickyThreadPress.allowForcedWrite(instance,source)||!dev.tensura.aci.ScopedCoreClouds.antiWrite((LivingEntity)(Object)this,instance,source))ci.cancel();
    }
    @WrapOperation(method="addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/effect/MobEffectInstance;update(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$foreignGazeRefresh(MobEffectInstance current,MobEffectInstance incoming,Operation<Boolean> original){
        SnakeEyeChannel.externalMerge((LivingEntity)(Object)this,current,incoming);
        return original.call(current,incoming);
    }
}
