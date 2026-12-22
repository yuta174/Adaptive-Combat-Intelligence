package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedSpiritUnion;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

final class ScopedSpiritUnionMixins {
    @Pseudo @Mixin(targets=ScopedSpiritUnion.TYPE,remap=false)
    static abstract class Press implements ScopedSpiritUnion.InputHook {
        @WrapMethod(method="onPressed")
        private void aci$unionInput(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
            ScopedSpiritUnion.enter(i,a,key,mode,()->stock.call(i,a,key,mode));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
        private boolean aci$unionPayment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
            return ScopedSpiritUnion.debit(a,i,mode,()->stock.call(a,i,mode));
        }
        @WrapOperation(method="onPressed",require=1,at=@At(value="INVOKE",target=
            "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$unionCarrier(LivingEntity a,MobEffectInstance effect,Operation<Boolean> stock){
            return ScopedSpiritUnion.offer(a,effect,()->stock.call(a,effect));
        }
    }
    @Pseudo @Mixin(targets=ScopedSpiritUnion.EFFECT,remap=false)
    static abstract class Carrier implements ScopedSpiritUnion.EffectHook {
        @WrapMethod(method="onDamagingEntity")
        private boolean aci$onlyOriginal(LivingEntity a,LivingEntity victim,DamageSource damage,
                                         Changeable<Float> amount,Operation<Boolean> stock){
            return ScopedSpiritUnion.offensive(a,victim,damage,()->stock.call(a,victim,damage,amount));
        }
    }
}
