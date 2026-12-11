package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.SnakeEyeChannel;
import io.github.manasmods.manascore.skill.api.*;
import io.github.manasmods.tensura.ability.skill.extra.SnakeEyeSkill;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=SnakeEyeSkill.class,remap=false)
abstract class SnakeEyeChannelMixin {
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int ticks,int mode,CallbackInfoReturnable<Boolean> cir){
        if(!SnakeEyeChannel.claim(actor,skill,ticks,mode))cir.setReturnValue(false);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original,
                             ManasSkillInstance expected,LivingEntity caster,int ticks,int expectedMode){
        if(SnakeEyeChannel.scoped(caster)&&(actor!=caster||skill!=expected||mode!=expectedMode))return true;
        return SnakeEyeChannel.debit(actor,skill,ticks,mode,()->original.call(actor,skill,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZ)Lnet/minecraft/world/entity/LivingEntity;"))
    private LivingEntity aci$gaze(LivingEntity actor,double reach,boolean multi,Operation<LivingEntity> original){
        return SnakeEyeChannel.selection(actor,reach,multi,()->original.call(actor,reach,multi));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$install(LivingEntity target,MobEffectInstance effect,Entity source,ManasSkill skill,int mode,Operation<Boolean> original){
        return SnakeEyeChannel.install(target,effect,source,skill,mode,()->original.call(target,effect,source,skill,mode));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void aci$sound(Level level,Player player,double x,double y,double z,SoundEvent cue,SoundSource source,float volume,float pitch,
                          Operation<Void> original,ManasSkillInstance skill,LivingEntity actor,int tick,int mode){
        SnakeEyeChannel.sound(actor,()->original.call(level,player,x,y,z,cue,source,volume,pitch));
    }
}
