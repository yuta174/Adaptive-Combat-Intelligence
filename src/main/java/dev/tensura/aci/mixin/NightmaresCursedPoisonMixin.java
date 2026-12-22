package dev.tensura.aci.mixin;

import dev.tensura.aci.Combat;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.tensura.effect.template.TensuraMobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets="com.github.hvnbael.trnightmare.ability.skill.unique.DeadlyPoisonHelper",remap=false)
abstract class NightmaresCursedPoisonMixin {
    @Redirect(method="tryCursedPoisonPress",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private static boolean aci$nativeTarget(LivingEntity target,MobEffectInstance effect,Entity caster,ManasSkill skill,int mode){
        return (caster==null||Combat.allowNativeEffectTarget(skill,caster.getUUID(),target,mode))
            &&TensuraMobEffect.addEffect(target,effect,caster,skill,mode);
    }
}
