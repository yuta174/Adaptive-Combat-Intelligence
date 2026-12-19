package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.EndermanShadowVeil;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.ShadowMotionSkill;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ShadowMotionSkill.class,remap=false)
abstract class EndermanShadowVeilMixin {
    @WrapMethod(method="onHeld")
    private boolean aci$shadowHeld(ManasSkillInstance i,LivingEntity a,int at,int mode,Operation<Boolean> op){
        return EndermanShadowVeil.enter(i,a,at,mode)&&op.call(i,a,at,mode);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$heldNativeCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> op){
        return EndermanShadowVeil.outOfEnergy(a,i,mode,()->op.call(a,i,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$ownedEffect(LivingEntity a,MobEffectInstance e,Operation<Boolean> op){
        return EndermanShadowVeil.write(a,e,()->op.call(a,e));
    }
}
