package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreClouds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCoreClouds.DUST_CLOUD,remap=false)
abstract class ScopedTrAddonCrystalDustCloudMixin implements ScopedCoreClouds.DustField {
    @WrapMethod(method="canHitEntity")
    private boolean aci$canHit(Entity t,Operation<Boolean> original){
        return ScopedCoreClouds.allow((Entity)(Object)this,t)&&original.call(t);
    }
    @WrapMethod(method="applyEffect")
    private void aci$hit(LivingEntity t,boolean first,Operation<Void> original){
        if(ScopedCoreClouds.allow((Entity)(Object)this,t))original.call(t,first);
    }
    @WrapOperation(method="applyEffect",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$slow(LivingEntity t,MobEffectInstance effect,Entity source,Operation<Boolean> original){
        return ScopedCoreClouds.dustSlow((Entity)(Object)this,t,effect,source,()->original.call(t,effect,source));
    }
}
