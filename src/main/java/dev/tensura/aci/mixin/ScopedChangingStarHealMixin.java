package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChangingStar;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedChangingStarHealMixin {
    @WrapMethod(method="heal(F)V")
    private void aci$onlyActualNativeRegeneration(float amount,Operation<Void> stock){
        ScopedChangingStar.healEntry((LivingEntity)(Object)this,amount,()->stock.call(amount));
    }
    @WrapOperation(method="heal(F)V",require=1,at=@At(value="INVOKE",
        target="Lnet/neoforged/neoforge/event/EventHooks;onLivingHeal(Lnet/minecraft/world/entity/LivingEntity;F)F"))
    private float aci$boundNativeHealEvent(LivingEntity a,float amount,Operation<Float> stock){
        return ScopedChangingStar.healEvent(a,amount,()->stock.call(a,amount));
    }
    @WrapOperation(method="heal(F)V",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;setHealth(F)V"))
    private void aci$lateAfterLivingHealEvent(LivingEntity a,float next,Operation<Void> stock){
        if(ScopedChangingStar.healWrite(a,next))stock.call(a,next);
    }
}
