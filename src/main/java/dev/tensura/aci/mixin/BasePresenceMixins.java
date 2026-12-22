package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ArcaneSenseToggles;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.GodwolfSenseSkill;
import io.github.manasmods.tensura.ability.skill.extra.HeavenlyEyeSkill;
import io.github.manasmods.tensura.ability.skill.intrinsic.EyeOfTruthSkill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

public final class BasePresenceMixins {
    @Mixin(value={GodwolfSenseSkill.class,HeavenlyEyeSkill.class,EyeOfTruthSkill.class},remap=false)
    static abstract class Sense implements ArcaneSenseToggles.BasePresenceWoven {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/AttributeHelper;addPresenceSense(Lnet/minecraft/world/entity/LivingEntity;D)V"))
        private void aci$nativeSenseOn(LivingEntity recipient,double amount,Operation<Void> stock,ManasSkillInstance skill,LivingEntity actor){
            if(recipient!=actor){stock.call(recipient,amount);return;}
            ArcaneSenseToggles.personalPart(skill,actor,amount,true,()->stock.call(recipient,amount));
        }
        @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/AttributeHelper;removePresenceSense(Lnet/minecraft/world/entity/LivingEntity;D)V"))
        private void aci$nativeSenseOff(LivingEntity recipient,double amount,Operation<Void> stock,ManasSkillInstance skill,LivingEntity actor){
            if(recipient!=actor){stock.call(recipient,amount);return;}
            ArcaneSenseToggles.personalPart(skill,actor,amount,false,()->stock.call(recipient,amount));
        }
    }
    @Mixin(value=HeavenlyEyeSkill.class,remap=false)
    static abstract class DodgeNegate {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
        private void aci$nativeEyeAdd(AttributeInstance slot,AttributeModifier value,Operation<Void> stock,ManasSkillInstance skill,LivingEntity actor){
            if(!ArcaneSenseToggles.personalDirect(skill,actor,slot,value))stock.call(slot,value);
        }
        @WrapOperation(method="onToggleOff",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
        private boolean aci$nativeEyeRemove(AttributeInstance slot,ResourceLocation key,Operation<Boolean> stock,ManasSkillInstance skill,LivingEntity actor){
            return ArcaneSenseToggles.personalMayRemove(skill,actor,slot,key)&&stock.call(slot,key);
        }
    }
    private BasePresenceMixins(){}
}
