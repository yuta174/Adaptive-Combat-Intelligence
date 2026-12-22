package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.FlameManipulationSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=FlameManipulationSkill.class,remap=false)
abstract class FlameCounterInputMixin {
    @WrapMethod(method="onPressed")
    private void aci$guardPress(ManasSkillInstance s,LivingEntity a,int key,int mode,Operation<Void> original){
        if(FlameBreathChannel.enterPressed(a,s,key,mode))original.call(s,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$guardHold(ManasSkillInstance s,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return FlameBreathChannel.enterHeld(a,s,mode)&&original.call(s,a,tick,mode);
    }
}
