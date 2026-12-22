package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.TouchStatusLease;
import dev.tensura.aci.ScopedMysticCorroder;
import io.github.manasmods.tensura.storage.ability.AbilitySlot;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import java.util.UUID;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets="io.github.manasmods.tensura.effect.template.TensuraMobEffect",remap=false)
abstract class TouchStatusInstallMixin {
    @WrapOperation(method="addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/tensura/storage/ability/AbilitySlot;)Z",
        require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$holdNativeDissolveStatus(LivingEntity victim,MobEffectInstance effect,Entity originalSource,Operation<Boolean> stock,
            LivingEntity originalVictim,MobEffectInstance originalEffect,UUID source,AbilitySlot slot){
        return ScopedMysticCorroder.nativeStatus(victim,effect,originalSource,source,slot,()->stock.call(victim,effect,originalSource));
    }

    @WrapOperation(method="addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Ljava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z",
            at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$markNativeInstance(LivingEntity victim,MobEffectInstance effect,Entity originalSource,Operation<Boolean> original,
            LivingEntity expected,MobEffectInstance instance,UUID source,ManasSkill skill,int mode){
        return dev.tensura.aci.ScopedTimedControl.nativeInstall(victim,effect,source,skill,mode)&&TouchStatusLease.beforeInstall(victim,effect,source,skill,mode)
            &&dev.tensura.aci.ScopedNightmareHybridStatus.sourcedInstall(victim,effect,source,skill,mode,()->original.call(victim,effect,originalSource));
    }

    @WrapOperation(method="addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z",
        require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$markNativeEntitySlot(LivingEntity victim,MobEffectInstance effect,Entity direct,Operation<Boolean> original,
            LivingEntity expected,MobEffectInstance instance,Entity actor,ManasSkill skill,int mode){
        return dev.tensura.aci.ScopedNightmareHybridStatus.sourcedInstall(victim,effect,actor==null?null:actor.getUUID(),skill,mode,
            ()->original.call(victim,effect,direct));
    }

    @WrapOperation(method="addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;)Z",
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private static boolean aci$markNativeShortCall(LivingEntity victim,MobEffectInstance effect,Entity direct,Operation<Boolean> original,
            LivingEntity expected,MobEffectInstance instance,Entity actor,ManasSkill skill){
        return TouchStatusLease.beforeInstall(victim,effect,actor==null?null:actor.getUUID(),skill,0)&&original.call(victim,effect,direct);
    }
}
