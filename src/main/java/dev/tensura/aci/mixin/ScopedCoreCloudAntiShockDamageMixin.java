package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.manascore.network.api.util.Changeable;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.handler.DamagingHandler",remap=false)
abstract class ScopedCoreCloudAntiShockDamageMixin {
    @WrapOperation(method="lambda$init$3(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;Lio/github/manasmods/manascore/network/api/util/Changeable;)Ldev/architectury/event/EventResult;",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"))
    private static boolean aci$nativeCapOnlyForOriginalBlow(LivingEntity t,Holder<MobEffect> type,Operation<Boolean> original,
            LivingEntity victim,DamageSource source,Changeable<Float> damage){
        return original.call(t,type)&&t==victim&&ScopedCoreClouds.antiEffectAuthority(t,t.getEffect(type),source);
    }
}
