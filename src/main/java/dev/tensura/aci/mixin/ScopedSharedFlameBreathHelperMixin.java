package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.TensuraSkill;
import io.github.manasmods.tensura.ability.skill.extra.FlameManipulationSkill;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=FlameManipulationSkill.class,remap=false)
abstract class ScopedSharedFlameBreathHelperMixin {
    @WrapOperation(method="spawnFlameBreath",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"),require=1)
    private static boolean aci$doNotConsumeForeignBlackBurn(LivingEntity actor,Holder<MobEffect> effect,Operation<Boolean> stock,
            LivingEntity caster,ManasSkillInstance i,TensuraSkill ability,int mode,int tick){
        return !FlameBreathChannel.sharedFlameInput(caster,i)&&stock.call(actor,effect);
    }
    @WrapOperation(method="spawnFlameBreath",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/LivingEntity;clearFire()V"),require=1)
    private static void aci$doNotConsumeForeignVanillaFire(LivingEntity actor,Operation<Void> stock,
            LivingEntity caster,ManasSkillInstance i,TensuraSkill ability,int mode,int tick){
        if(!FlameBreathChannel.sharedFlameInput(caster,i)||actor==caster&&actor.getRemainingFireTicks()==0)stock.call(actor);
    }
}
