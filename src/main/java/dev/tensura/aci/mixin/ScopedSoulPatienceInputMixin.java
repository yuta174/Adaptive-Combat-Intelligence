package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedSoulPatience;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.intrinsic.humansoul.PatienceSoulSkill",remap=false)
abstract class ScopedSoulPatienceInputMixin implements ScopedSoulPatience.ScopedSkill {
    @WrapMethod(method="onPressed")
    private void aci$press(ManasSkillInstance i,LivingEntity a,int key,int mode,Operation<Void> o){
        if(ScopedSoulPatience.enter(i,a,key,mode))o.call(i,a,key,mode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> o){
        return ScopedSoulPatience.pay(a,i,mode,()->o.call(a,i,mode));
    }
}
