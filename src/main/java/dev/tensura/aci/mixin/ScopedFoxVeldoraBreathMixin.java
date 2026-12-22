package dev.tensura.aci.mixin;

import dev.tensura.aci.FlameBreathChannel;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.foxablazeultimate.ability.skill.veldora.VeldoraSkill",remap=false)
abstract class ScopedFoxVeldoraBreathMixin implements dev.tensura.aci.ScopedAddonBreaths.Woven {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> stock){
        if(FlameBreathChannel.enterPressed(a,i,key,mode))stock.call(i,a,key,mode);
    }
    @WrapMethod(method="onHeld")
    private boolean aci$held(ManasSkillInstance i,LivingEntity a,int tick,int mode,Operation<Boolean> stock){
        return FlameBreathChannel.enterAddonHeld(a,i,tick,mode)&&stock.call(i,a,tick,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$payment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return FlameBreathChannel.payAddon(a,i,mode,()->stock.call(a,i,mode));
    }
    @WrapOperation(method="applyBreathWindPressure",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;push(DDD)V"))
    private void aci$onlyNativeFoe(LivingEntity target,double x,double y,double z,Operation<Void> stock,LivingEntity caster,double range){
        if(FlameBreathChannel.addonPush(caster,target))stock.call(target,x,y,z);
    }
    @WrapMethod(method="onRelease")
    private void aci$finish(ManasSkillInstance i,LivingEntity a,int held,int key,int mode,Operation<Void> stock){
        if(dev.tensura.aci.ScopedAddonBreaths.allowNativeEnd(a,i,key,mode))stock.call(i,a,held,key,mode);
    }
}
