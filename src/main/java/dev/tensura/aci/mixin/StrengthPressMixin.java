package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.StrengthPress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.StrengthSkill;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=StrengthSkill.class,remap=false)
abstract class StrengthPressMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!StrengthPress.claim(actor,skill,key,mode))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original,
                             ManasSkillInstance expected,LivingEntity caster,int key,int requested){
        if(StrengthPress.scoped(caster)&&(actor!=caster||skill!=expected||mode!=requested))return true;
        return StrengthPress.debit(actor,skill,key,mode,()->original.call(actor,skill,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"),require=2)
    private void aci$cooldown(ManasSkillInstance instance,int ticks,int slotMode,Operation<Void> original,
                             ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if((!StrengthPress.scoped(actor)||instance==skill&&slotMode==mode)&&StrengthPress.cooldown(actor,skill,key,mode,ticks))
            original.call(instance,ticks,slotMode);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"))
    private boolean aci$neverUncast(LivingEntity target,Holder<MobEffect> effect,Operation<Boolean> original,
                                  ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return !StrengthPress.scoped(actor)&&original.call(target,effect);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;)Z"))
    private boolean aci$effect(LivingEntity target,MobEffectInstance effect,Operation<Boolean> original,
                             ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return StrengthPress.install(actor,target,skill,key,mode,effect,()->original.call(target,effect));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),require=2)
    private void aci$sound(Level level,Player player,double x,double y,double z,SoundEvent cue,SoundSource source,float volume,float pitch,
                          Operation<Void> original,ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(StrengthPress.cue(actor,level,skill,key,mode))original.call(level,player,x,y,z,cue,source,volume,pitch);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/particle/TensuraParticleHelper;spawnServerParticles(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/particles/ParticleOptions;DDD)V"),require=2)
    private void aci$particles(Level level,ParticleOptions effect,double x,double y,double z,Operation<Void> original,
                              ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(StrengthPress.cue(actor,level,skill,key,mode))original.call(level,effect,x,y,z);
    }
}
