package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.NativeSelfEffectPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only scoped ACI calls are checked. Ordinary native/player inputs are untouched. */
@Pseudo
@Mixin(targets="com.foxablazeultimate.ability.skill.velgrynd.VelgryndSkill",remap=false)
abstract class ExcitationMixin implements NativeSelfEffectPress.ExcitationHook {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$admit(ManasSkillInstance s,LivingEntity a,int key,int mode,CallbackInfo ci){
        if(!NativeSelfEffectPress.enter(a,s,key,mode))ci.cancel();
    }
    @WrapOperation(method="onExcitation",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$confirmDebit(LivingEntity a,ManasSkillInstance s,int mode,Operation<Boolean> original){
        return NativeSelfEffectPress.debit(a,s,mode,()->original.call(a,s,mode));
    }
    // Reentrant callbacks may attach an avatar after the initial no-avatar check.
    // Limit both native application sites to the original caster during an ACI press.
    @WrapOperation(method="onExcitation",require=2,at=@At(value="INVOKE",
        target="Lcom/foxablazeultimate/ability/skill/velgrynd/VelgryndSkill;applyExcitation(Lnet/minecraft/world/entity/LivingEntity;I)V"))
    private void aci$selfOnly(LivingEntity recipient,int duration,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity actor,net.minecraft.server.level.ServerLevel level,int mode){
        if (!NativeSelfEffectPress.scoped(actor) || actor==recipient) original.call(recipient,duration);
    }
    @WrapOperation(method="applyExcitation",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private static boolean aci$oneApply(LivingEntity a,MobEffectInstance effect,Operation<Boolean> original){
        return NativeSelfEffectPress.install(a,effect,()->original.call(a,effect));
    }
}
