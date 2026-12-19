package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsSovereignRays;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.maxime.infernoskills.server.ServerFx",remap=false)
abstract class XzsSovereignRaysEffectsMixin {
 @WrapOperation(method="lambda$burn$0",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
 private boolean aci$hurt(LivingEntity t,DamageSource s,float d,Operation<Boolean> original){
    return dev.tensura.aci.XzsHeatBlade.damage(this,t,s,d)&&XzsSovereignRays.damage(this,t,s,d)&&original.call(t,s,d);
 }
 @WrapOperation(method="burn",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"))
 private void aci$ignite(LivingEntity t,float seconds,Operation<Void> original){
    if(dev.tensura.aci.XzsHeatBlade.allowed(this,t)&&XzsSovereignRays.allowed(this,t))original.call(t,seconds);
 }
}
