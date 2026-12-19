package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets={
    "io.github.manasmods.tensura.ability.skill.intrinsic.IceBreathSkill",
    "io.github.manasmods.tensura.ability.skill.intrinsic.ThunderBreathSkill",
    "io.github.manasmods.tensura.ability.skill.intrinsic.ParalysingBreathSkill",
    "io.github.manasmods.tensura.ability.skill.intrinsic.PoisonousBreathSkill"
},remap=false)
abstract class IntrinsicBreathInputMixin {
    @WrapMethod(method="onPressed")
    private void aci$guardPress(ManasSkillInstance s,LivingEntity a,int key,int mode,Operation<Void> original){
        if(FlameBreathChannel.enterPressed(a,s,key,mode))original.call(s,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$guardHold(ManasSkillInstance s,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return FlameBreathChannel.enterHeld(a,s,mode)&&original.call(s,a,tick,mode);
    }
}
