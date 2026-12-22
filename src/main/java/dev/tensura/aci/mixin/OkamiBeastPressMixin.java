package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.OkamiBeast;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.intrinsic.BeastTransformationSkill;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=BeastTransformationSkill.class,remap=false)
abstract class OkamiBeastPressMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$admit(ManasSkillInstance i,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!OkamiBeast.enter(i,actor,key,mode))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$preserveNativePayment(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> original){
        return OkamiBeast.insufficient(a,i,mode,()->original.call(a,i,mode));
    }
}
