package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedArcaneHolyHit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedHolyChildDamageBoundaryMixin {
    @WrapOperation(method="actuallyHurt",require=1,
        at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/common/CommonHooks;onLivingDamagePre(Lnet/minecraft/world/entity/LivingEntity;Lnet/neoforged/neoforge/common/damagesource/DamageContainer;)F"))
    private float aci$exactDamageWindow(LivingEntity a,DamageContainer data,Operation<Float> stock){
        return ScopedArcaneHolyHit.damagePre(a,data,()->stock.call(a,data));
    }
    @WrapOperation(method="actuallyHurt",require=1,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void aci$neverDoubleKill(LivingEntity a,float hp,Operation<Void> stock,DamageSource source,float input){
        if(ScopedArcaneHolyHit.childHealth(a,source,hp))stock.call(a,hp);
    }
}
