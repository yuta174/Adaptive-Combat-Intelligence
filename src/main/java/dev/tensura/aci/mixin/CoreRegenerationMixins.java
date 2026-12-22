package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.CoreRegenerationStances;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.SelfRegenerationSkill;
import io.github.manasmods.tensura.ability.skill.extra.InfiniteRegenerationSkill;
import io.github.manasmods.tensura.ability.skill.extra.UltraspeedRegenerationSkill;
import net.minecraft.world.entity.*;
import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

public final class CoreRegenerationMixins {
    @Mixin(value={SelfRegenerationSkill.class,UltraspeedRegenerationSkill.class},remap=false)
    static abstract class Ordinary implements CoreRegenerationStances.Woven {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$captureNativeRecovery(LivingEntity recipient,MobEffectInstance effect,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity actor){
            if(recipient!=actor)return stock.call(recipient,effect);
            return CoreRegenerationStances.capture(actor,i,(ManasSkill)(Object)this,effect,()->stock.call(recipient,effect));
        }
    }
    @Mixin(value=SelfRegenerationSkill.class,remap=false)
    static abstract class SelfRefresh {
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$refreshSelfRecovery(LivingEntity recipient,MobEffectInstance effect,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity actor){
            if(recipient!=actor)return stock.call(recipient,effect);
            return CoreRegenerationStances.capture(actor,i,(ManasSkill)(Object)this,effect,()->stock.call(recipient,effect));
        }
    }
    @Mixin(value=InfiniteRegenerationSkill.class,remap=false)
    static abstract class Infinite implements CoreRegenerationStances.Woven {
        @WrapOperation(method="onToggleOn",require=1,at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;)Z"))
        private boolean aci$captureSourceRecovery(LivingEntity recipient,MobEffectInstance effect,Entity source,ManasSkill ability,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity actor){
            if(recipient!=actor||source!=null||ability!=(Object)this)return stock.call(recipient,effect,source,ability);
            return CoreRegenerationStances.capture(actor,i,ability,effect,()->stock.call(recipient,effect,source,ability));
        }
    }
    @Mixin(value={io.github.manasmods.tensura.ability.skill.intrinsic.WaterBreathingSkill.class,
        io.github.manasmods.tensura.ability.skill.unique.SurvivorSkill.class,
        io.github.manasmods.tensura.ability.skill.unique.TunerSkill.class},remap=false)
    static abstract class SurvivalPoll implements CoreRegenerationStances.Woven {
        @WrapOperation(method="onTick",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
        private boolean aci$nativeSurvivalPoll(LivingEntity recipient,MobEffectInstance effect,Operation<Boolean> stock,ManasSkillInstance i,LivingEntity actor){
            if(recipient!=actor)return stock.call(recipient,effect);
            return CoreRegenerationStances.capture(actor,i,(ManasSkill)(Object)this,effect,()->stock.call(recipient,effect));
        }
    }
    private CoreRegenerationMixins(){}
}
