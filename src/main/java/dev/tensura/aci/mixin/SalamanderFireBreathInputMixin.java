package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.FlameBreathChannel;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.At;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.fire.FireBreathMagic;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=FireBreathMagic.class,remap=false)
abstract class SalamanderFireBreathInputMixin {
    @WrapMethod(method="onPressed")
    private void aci$guardPress(ManasSkillInstance s,LivingEntity a,int key,int mode,Operation<Void> original){
        if(FlameBreathChannel.enterPressed(a,s,key,mode))original.call(s,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$guardHold(ManasSkillInstance s,LivingEntity a,int tick,int mode,Operation<Boolean> original){
        return FlameBreathChannel.enterHeld(a,s,mode)&&original.call(s,a,tick,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeMeter(LivingEntity a,ManasSkillInstance s,int mode,Operation<Boolean> original,
                                    ManasSkillInstance input,LivingEntity actor,int tick,int modeAgain){
        return FlameBreathChannel.meter(a,s,mode,tick,()->original.call(a,s,mode));
    }
}
