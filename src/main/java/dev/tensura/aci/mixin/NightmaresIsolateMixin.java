package dev.tensura.aci.mixin;

import dev.tensura.aci.Combat;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.holy.IsolateMagic",remap=false)
public abstract class NightmaresIsolateMixin {
    @Redirect(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$nativeTarget(LivingEntity target,MobEffectInstance effect,UUID caster,ManasSkill skill,int mode) {
        return Combat.allowNativeEffectTarget(skill,caster,target,mode)
            &&TensuraMobEffect.addEffect(target,effect,caster,skill,mode);
    }
}
