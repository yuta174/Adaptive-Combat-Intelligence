package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.ThoughtAccelerationSkill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=ThoughtAccelerationSkill.class,remap=false)
abstract class ScopedCorePhaserThoughtMixin {
    @WrapOperation(method="onToggle",require=2,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private static void aci$recordNativeModifier(AttributeInstance dest,AttributeModifier mod,Operation<Void> stock,
            ManasSkillInstance i,LivingEntity a,ResourceLocation key,boolean on){
        if(!ArcaneSenseToggles.phaserThoughtAdd(a,i,key,dest,mod))stock.call(dest,mod);
    }
    @WrapOperation(method="onToggle",require=2,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private static boolean aci$removeOnlyNativeOwner(AttributeInstance dest,ResourceLocation id,Operation<Boolean> stock,
            ManasSkillInstance i,LivingEntity a,ResourceLocation key,boolean on){
        return ArcaneSenseToggles.phaserThoughtMayRemove(a,i,key,dest)&&stock.call(dest,id);
    }
}
