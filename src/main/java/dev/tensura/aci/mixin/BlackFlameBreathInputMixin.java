package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.FlameBreathChannel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.BlackFlameSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=BlackFlameSkill.class,remap=false)
abstract class BlackFlameBreathInputMixin {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        if(!FlameBreathChannel.mysticismScope(a)||FlameBreathChannel.enterPressed(a,i,key,mode))stock.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int ticks,int mode,Operation<Boolean> stock){
        return FlameBreathChannel.enterMysticismHeld(a,i,ticks,mode)&&stock.call(i,a,ticks,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$payment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return FlameBreathChannel.meterMysticism(a,i,mode,()->stock.call(a,i,mode));
    }
}
