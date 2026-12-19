package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.*;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.github.hvnbael.trnightmare.registry.NightmareMobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.effect.IceEncasedEffect",remap=false)
abstract class ScopedGoldDevilIceMixin {
    @Inject(method="applyEffectTick",at=@At("HEAD"),require=1)
    private void aci$rememberExactCarrier(LivingEntity t,int amp,CallbackInfoReturnable<Boolean> ci,
            @Share("aci$ice") LocalRef<ScopedNightmareHybridStatus.Mark> scope){
        scope.set(ScopedNightmareHybridStatus.capture(t,t.getEffect(NightmareMobEffects.ICE_ENCASED)));
    }
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"),require=1)
    private void aci$ownedBodyMotion(LivingEntity t,double x,double y,double z,Operation<Void> stock,
            @Share("aci$ice") LocalRef<ScopedNightmareHybridStatus.Mark> scope){
        if(ScopedNightmareHybridStatus.mayTick(scope.get(),t))stock.call(t,x,y,z);
    }
    @WrapOperation(method="applyEffectTick",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/navigation/PathNavigation;stop()V"),require=1)
    private void aci$ownedPath(PathNavigation nav,Operation<Void> stock,LivingEntity t,int amp,
            @Share("aci$ice") LocalRef<ScopedNightmareHybridStatus.Mark> scope){
        if(ScopedNightmareHybridStatus.mayTick(scope.get(),t))stock.call(nav);
    }
}
