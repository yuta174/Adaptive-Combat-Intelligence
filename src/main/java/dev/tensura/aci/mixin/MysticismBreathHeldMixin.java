package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets={
    "io.github.Memoires.mysticism.ability.skill.extra.CryogenicCessationSkill",
    "io.github.Memoires.mysticism.ability.skill.extra.ProfanedProminenceSkill",
    "io.github.Memoires.mysticism.ability.skill.extra.IceManipulationSkill",
    "io.github.Memoires.mysticism.ability.skill.extra.IceDominationSkill",
    "io.github.Memoires.mysticism.ability.skill.unique.ReshiramSkill"
},remap=false)
abstract class MysticismBreathHeldMixin {
    @WrapMethod(method="onHeld")
    private boolean aci$guardHeld(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return FlameBreathChannel.enterMysticismHeld(a,i,tick,mode)&&original.call(i,a,tick,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeMeter(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return FlameBreathChannel.meterMysticism(a,i,mode,()->original.call(a,i,mode));
    }
}
