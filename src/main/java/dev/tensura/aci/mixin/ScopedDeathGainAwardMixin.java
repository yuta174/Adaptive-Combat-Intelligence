package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDeathGain;
import io.github.manasmods.tensura.handler.DeathHandler;
import net.minecraft.core.Holder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=DeathHandler.class,remap=false)
abstract class ScopedDeathGainAwardMixin {
    @WrapOperation(method="lambda$init$1",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/handler/DeathHandler;gainEPEntity(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private static void aci$realDeathAward(LivingEntity beneficiary,LivingEntity victim,double points,Operation<Void> stock,
            LivingEntity dying,DamageSource fatal){
        ScopedDeathGain.fromDeath(beneficiary,victim,points,dying,fatal,()->stock.call(beneficiary,victim,points));
    }
    @WrapMethod(method="gainEPEntity(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;D)V")
    private static void aci$isolatedAward(LivingEntity beneficiary,LivingEntity victim,double points,Operation<Void> stock){
        ScopedDeathGain.withNativeAward(beneficiary,victim,points,()->stock.call(beneficiary,victim,points));
    }
    @WrapOperation(method="gainEPEntity",require=2,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"))
    private static double aci$realProgressionAttributes(LivingEntity beneficiary,Holder<Attribute> key,Operation<Double> stock){
        return ScopedDeathGain.readGain(beneficiary,key,()->stock.call(beneficiary,key));
    }
}
