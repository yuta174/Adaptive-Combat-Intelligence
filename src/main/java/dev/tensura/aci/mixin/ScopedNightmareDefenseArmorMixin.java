package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.NightmareDefenseStances;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
@Pseudo @Mixin(targets=NightmareDefenseStances.SCALES_SKILL,remap=false)
abstract class ScopedNightmareDefenseArmorMixin {
    @WrapOperation(method="modifier",require=1,at=@At(value="INVOKE",
        target="Lnet/minecraft/world/entity/ai/attributes/AttributeInstance;addTransientModifier(Lnet/minecraft/world/entity/ai/attributes/AttributeModifier;)V"))
    private static void aci$bindExactNativeArmorModifier(AttributeInstance a,AttributeModifier v,Operation<Void> original){
        NightmareDefenseStances.addIron(a,v,()->original.call(a,v));
    }
}
