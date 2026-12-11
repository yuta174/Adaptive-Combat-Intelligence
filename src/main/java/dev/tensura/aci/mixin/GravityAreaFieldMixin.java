package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedFields;
import io.github.manasmods.tensura.entity.magic.field.GravityField;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=GravityField.class,remap=false)
abstract class GravityAreaFieldMixin {
    @WrapOperation(method="applyMobEffects",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=4)
    private boolean aci$originalHostile(LivingEntity target,MobEffectInstance effect,Entity source,Operation<Boolean> original){
        return ScopedFields.gravityStatus((GravityField)(Object)this,target,effect,source,()->original.call(target,effect,source));
    }
}
