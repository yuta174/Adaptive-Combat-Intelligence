package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedVirtuosoCancel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets=ScopedVirtuosoCancel.IMPL,remap=false)
abstract class ScopedVirtuosoCancelMixin implements ScopedVirtuosoCancel.Woven {
    @WrapMethod(method="onBeingDamaged")
    private boolean aci$genuineReaction(ManasSkillInstance i,LivingEntity a,DamageSource d,float amount,Operation<Boolean> stock){
        return !ScopedVirtuosoCancel.entered(i,a,d)||stock.call(i,a,d,amount);
    }
    @WrapOperation(method="onBeingDamaged",require=1,
        at=@At(value="INVOKE",target="Lcom/github/lucifel/trvirtuoso/ability/skills/unique/LemegetonSkill;addMasteryPoint(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$actualMastery(@Coerce Object receiver,ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        ScopedVirtuosoCancel.mastery(i,a,()->stock.call(receiver,i,a));
    }
    @WrapOperation(method="onBeingDamaged",require=2,
        at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$actualCooldown(ManasSkillInstance receiver,int seconds,int mode,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,DamageSource d,float amount){
        ScopedVirtuosoCancel.cooldown(receiver,seconds,mode,i,a,()->stock.call(receiver,seconds,mode));
    }
}
