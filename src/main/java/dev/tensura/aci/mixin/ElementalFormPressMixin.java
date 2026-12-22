package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NativeSelfEffectPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.MagicElementalTransformSkill;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=MagicElementalTransformSkill.class,remap=false)
abstract class ElementalFormPressMixin implements NativeSelfEffectPress.ElementalHook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$admit(ManasSkillInstance s,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!NativeSelfEffectPress.enter(a,s,key,mode))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity a,ManasSkillInstance s,int mode,Operation<Boolean> original){
        return NativeSelfEffectPress.debit(a,s,mode,()->original.call(a,s,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$apply(LivingEntity a,MobEffectInstance effect,Operation<Boolean> original){
        return NativeSelfEffectPress.install(a,effect,()->original.call(a,effect));
    }
}
