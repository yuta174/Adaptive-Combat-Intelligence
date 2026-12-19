package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ShinjiAllyHealer;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.HealerSkill;
import io.github.manasmods.tensura.registry.effect.TensuraMobEffects;
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=HealerSkill.class, remap=false)
abstract class ShinjiAllyHealerMixin {
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$focusHeal(LivingEntity self,double reach,boolean alternative,Operation<LivingEntity> stock,
             ManasSkillInstance i,LivingEntity actor,int key,int mode){
        return ShinjiAllyHealer.nativeTarget(self,reach,alternative,i,mode,()->stock.call(self,reach,alternative));
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"),require=1)
    private boolean aci$cureEnergy(LivingEntity self,ManasSkillInstance i,int mode,Operation<Boolean> stock){
        return ShinjiAllyHealer.nativeCureEnergy(self,i,mode,()->stock.call(self,i,mode));
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hasEffect(Lnet/minecraft/core/Holder;)Z"),require=1)
    private boolean aci$cureBranch(LivingEntity recipient,Holder<MobEffect> effect,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity actor,int key,int mode){
        return ShinjiAllyHealer.nativeCureBranch(recipient,actor,i,mode,
            effect.equals(TensuraMobEffects.getReference(TensuraMobEffects.INFECTION)),()->stock.call(recipient,effect));
    }
}
