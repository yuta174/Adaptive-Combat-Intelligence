package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SpiritPulse;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.ElementalTransformSkill;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ElementalTransformSkill.class,remap=false)
abstract class SpiritPulseMixin implements SpiritPulse.Scoped {
    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeCost(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original) {
        return SpiritPulse.outOfEnergy(actor,skill,mode,()->original.call(actor,skill,mode));
    }

    @WrapOperation(method="onHeld",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/skill/ElementalTransformSkill;onDamageEntity(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/damagesource/DamageSource;)V"))
    private void aci$oneContact(ElementalTransformSkill receiver,ManasSkillInstance skill,LivingEntity victim,
            DamageSource source,Operation<Void> original,ManasSkillInstance held,LivingEntity actor,int ticks,int mode) {
        if (SpiritPulse.allow(actor,skill,victim,ticks,mode)) original.call(receiver,skill,victim,source);
    }
}
