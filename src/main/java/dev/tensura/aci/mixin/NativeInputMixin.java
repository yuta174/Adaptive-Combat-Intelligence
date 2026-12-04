package dev.tensura.aci.mixin;

import dev.tensura.aci.Combat;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SkillStorage.class, remap = false)
abstract class NativeInputMixin {
    @Redirect(method = "startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
        at = @At(value = "INVOKE", target = "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onPressed(Lnet/minecraft/world/entity/LivingEntity;II)V"))
    private void aci$validatePress(ManasSkillInstance instance, LivingEntity actor, int key, int mode) {
        Combat.validateNativeInput(instance, actor, key, mode);
        instance.onPressed(actor, key, mode);
    }

    @Redirect(method = "handleSkillRelease",
        at = @At(value = "INVOKE", target = "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onRelease(Lnet/minecraft/world/entity/LivingEntity;III)V"))
    private void aci$validateRelease(ManasSkillInstance instance, LivingEntity actor, int ticks, int key, int mode) {
        Combat.validateNativeInput(instance, actor, key, mode);
        instance.onRelease(actor, ticks, key, mode);
    }
}
