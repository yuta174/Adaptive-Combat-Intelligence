package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSandalphonDispel;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedSandalphonRemoveMixin{
    @WrapMethod(method="removeEffect")
    private boolean aci$transferExactIntent(Holder<MobEffect> effect,Operation<Boolean> stock){
        return ScopedSandalphonDispel.onceRemoval((LivingEntity)(Object)this,effect,()->stock.call(effect));
    }
    @WrapOperation(method="removeEffect",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffectNoUpdate(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
    private MobEffectInstance aci$recheckAfterNeoForgeRemovalEvent(LivingEntity t,Holder<MobEffect> effect,Operation<MobEffectInstance> stock){
        return ScopedSandalphonDispel.finalRemoval(t,effect)?stock.call(t,effect):null;
    }
}
