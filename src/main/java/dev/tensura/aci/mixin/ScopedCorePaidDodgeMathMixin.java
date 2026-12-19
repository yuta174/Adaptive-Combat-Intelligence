package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCorePaidDodge;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedCorePaidDodge.MATH,remap=false)
abstract class ScopedCorePaidDodgeMathMixin implements ScopedCorePaidDodge.Woven {
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$onlySelectedDodge(AttributeInstance stat,AttributeModifier m,Operation<Void> stock,ManasSkillInstance i,LivingEntity a){
        ScopedCorePaidDodge.add(stat,m,i,a,()->stock.call(stat,m));
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$onlyOwnDodge(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity a){
        return ScopedCorePaidDodge.remove(stat,id,i,a,()->stock.call(stat,id));
    }
    @WrapOperation(method={"onToggleOn","onToggleOff"},require=2,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/ability/skill/extra/ThoughtAccelerationSkill;onToggle(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/resources/ResourceLocation;Z)V"))
    private void aci$noReadSpeedSideEffects(ManasSkillInstance i,LivingEntity a,ResourceLocation id,boolean on,Operation<Void> stock){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(i,a,id,on);
    }
    @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/AttributeHelper;multiplyChantSpeed(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$keepChant(LivingEntity a,double amt,Operation<Void> stock,ManasSkillInstance i,LivingEntity holder){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(a,amt);
    }
    @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/AttributeHelper;removeChantSpeed(Lnet/minecraft/world/entity/LivingEntity;D)V"))
    private void aci$keepForeignChant(LivingEntity a,double amt,Operation<Void> stock,ManasSkillInstance i,LivingEntity holder){
        if(!ScopedCorePaidDodge.suppress(i,a))stock.call(a,amt);
    }
    @WrapMethod(method="onTick")
    private void aci$skipOnlyBorrowedStudy(ManasSkillInstance i,LivingEntity a,Operation<Void> stock){
        if(ScopedCorePaidDodge.extraStudyTick(i,a))stock.call(i,a);
    }
}
