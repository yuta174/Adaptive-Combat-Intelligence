package dev.tensura.aci.mixin;

import dev.tensura.aci.Combat;
import dev.tensura.aci.ProjectileSpells;
import dev.tensura.aci.NativeSelfEffectPress;
import dev.tensura.aci.FlameBreathChannel;
import dev.tensura.aci.StickyThreadPress;
import dev.tensura.aci.SnakeEyeChannel;
import dev.tensura.aci.HeatWavePress;
import dev.tensura.aci.HeavySlashPress;
import dev.tensura.aci.BlackLightningPress;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.StrengthPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.impl.SkillStorage;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(value = SkillStorage.class, remap = false)
abstract class NativeInputMixin {
    @WrapMethod(method="startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z")
    private boolean aci$guardNestedPress(ManasSkillInstance instance,int key,int mode,Operation<Boolean> original){
        var actor=((SkillStorage)(Object)this).getOwner();
        if(ProjectileSpells.bladeScoped(actor))return ProjectileSpells.bladeStorage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(FlameBreathChannel.startingScope(actor)||FlameBreathChannel.pulsingScope(actor))
            return FlameBreathChannel.storage(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(NativeSelfEffectPress.scoped(actor))return NativeSelfEffectPress.store(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(HeavySlashPress.scoped(actor))return HeavySlashPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(BlackLightningPress.scoped(actor))return BlackLightningPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(HeatWavePress.scoped(actor))return HeatWavePress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(SnakeEyeChannel.scoped(actor))return SnakeEyeChannel.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(StickyThreadPress.scoped(actor))return StickyThreadPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
        if(!StrengthPress.scoped(actor))return original.call(instance,key,mode);
        return StrengthPress.storageCall(actor,instance,key,mode,()->original.call(instance,key,mode));
    }
    @Redirect(method = "startHoldSkill(Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;II)Z",
        at = @At(value = "INVOKE", target = "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onPressed(Lnet/minecraft/world/entity/LivingEntity;II)V"))
    private void aci$validatePress(ManasSkillInstance instance, LivingEntity actor, int key, int mode) {
        Combat.validateNativeInput(instance, actor, key, mode);
        if(ProjectileSpells.bladeScoped(actor))ProjectileSpells.bladeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(FlameBreathChannel.startingScope(actor))FlameBreathChannel.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(NativeSelfEffectPress.scoped(actor))NativeSelfEffectPress.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(HeavySlashPress.scoped(actor))HeavySlashPress.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(StrengthPress.scoped(actor))StrengthPress.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(BlackLightningPress.scoped(actor))BlackLightningPress.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(HeatWavePress.scoped(actor))HeatWavePress.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(SnakeEyeChannel.scoped(actor))SnakeEyeChannel.nativeDispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else if(StickyThreadPress.scoped(actor))StickyThreadPress.dispatch(actor,instance,key,mode,()->instance.onPressed(actor,key,mode));
        else instance.onPressed(actor,key,mode);
    }

    @Redirect(method = "handleSkillRelease",
        at = @At(value = "INVOKE", target = "Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;onRelease(Lnet/minecraft/world/entity/LivingEntity;III)V"))
    private void aci$validateRelease(ManasSkillInstance instance, LivingEntity actor, int ticks, int key, int mode) {
        Combat.validateNativeInput(instance, actor, key, mode);
        instance.onRelease(actor, ticks, key, mode);
    }
}
