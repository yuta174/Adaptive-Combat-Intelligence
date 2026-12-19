package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.tensura.entity.magic.barrier.AntiMagicAreaEntity;
import io.github.manasmods.tensura.entity.magic.barrier.AntiShockAreaEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value={AntiMagicAreaEntity.class,AntiShockAreaEntity.class},remap=false)
abstract class ScopedCoreCloudAntiBodyMixin {
    @WrapMethod(method="applyEffect")
    private void aci$originalOnly(LivingEntity t,Operation<Void> original){
        if(ScopedCoreClouds.allow((Entity)(Object)this,t))original.call(t);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$status(LivingEntity t,MobEffectInstance effect,Entity owner,Operation<Boolean> original){
        return ScopedCoreClouds.antiStatus((Entity)(Object)this,t,effect,owner,()->original.call(t,effect,owner));
    }
}
