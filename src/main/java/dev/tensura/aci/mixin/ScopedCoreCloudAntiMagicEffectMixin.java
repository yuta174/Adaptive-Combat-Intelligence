package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedCoreClouds;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=LivingEntity.class,remap=false)
abstract class ScopedCoreCloudAntiMagicEffectMixin {
    @WrapMethod(method="hasEffect")
    private boolean aci$liveOriginalMagicOnly(Holder<MobEffect> kind,Operation<Boolean> nativeCheck){
        var target=(LivingEntity)(Object)this;
        return nativeCheck.call(kind)&&ScopedCoreClouds.antiNativeMagic(target,target.getEffect(kind));
    }
}
