package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedDeathGain;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.unique.BerserkerSkill;
import io.github.manasmods.tensura.ability.skill.unique.GourmandSkill;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value={BerserkerSkill.class,GourmandSkill.class},remap=false)
abstract class ScopedDeathGainToggleMixin implements ScopedDeathGain.Hook {
    @WrapOperation(method="onToggleOn",require=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addOrReplacePermanentModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private void aci$captureActualModifier(AttributeInstance stat,AttributeModifier mod,Operation<Void> stock,
            ManasSkillInstance skill,LivingEntity actor){
        ScopedDeathGain.add(actor,skill,stat,mod,()->stock.call(stat,mod));
    }
    @WrapOperation(method="onToggleOff",require=2,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;removeModifier(Lnet/minecraft/resources/ResourceLocation;)Z"))
    private boolean aci$removeOnlyOurActualModifier(AttributeInstance stat,ResourceLocation id,Operation<Boolean> stock,
            ManasSkillInstance skill,LivingEntity actor){
        return ScopedDeathGain.remove(actor,skill,stat,id,()->stock.call(stat,id));
    }
}
