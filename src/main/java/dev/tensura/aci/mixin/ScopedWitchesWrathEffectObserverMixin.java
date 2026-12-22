package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedWitchesWrath;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedWitchesWrathEffectObserverMixin {
    @Inject(method="onEffectUpdated",at=@At("HEAD"),require=1)
    private void aci$giveForeignEffectUpdatePrecedence(MobEffectInstance carrier,boolean reapply,Entity source,CallbackInfo ci){
        ScopedWitchesWrath.foreignUpdate((LivingEntity)(Object)this,carrier);
    }
    @WrapMethod(method="removeEffect")
    private boolean aci$bindNativeRemoval(Holder<MobEffect> kind,Operation<Boolean> stock){
        return ScopedWitchesWrath.nativeRemoval((LivingEntity)(Object)this,kind,()->stock.call(kind));
    }
    @WrapOperation(method="removeEffect",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;removeEffectNoUpdate(Lnet/minecraft/core/Holder;)Lnet/minecraft/world/effect/MobEffectInstance;"))
    private MobEffectInstance aci$commitExactFreshCurseRemoval(LivingEntity t,Holder<MobEffect> kind,Operation<MobEffectInstance> stock){
        return ScopedWitchesWrath.commitRemoval(t,kind,()->stock.call(t,kind));
    }
}
