package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedAscensionSealer;
import io.github.manasmods.tensura.entity.magic.field.ShadowBindHands;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Observe a stock direct spiritual hit; the wrapped native call is never suppressed or changed. */
@Mixin(value=ShadowBindHands.class,remap=false)
abstract class ScopedSealerShadowObservationMixin {
    @WrapOperation(method="dealDamage(Lnet/minecraft/world/entity/Entity;FF)Z",require=1,
        at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/damage/TensuraDamageHelper;directSpiritualHurt(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$observeNativeSpirit(LivingEntity t,Entity a,DamageSource source,float raw,Operation<Boolean> stock){
        return ScopedAscensionSealer.observe((ShadowBindHands)(Object)this,t,a,source,raw,()->stock.call(t,a,source,raw));
    }
}

