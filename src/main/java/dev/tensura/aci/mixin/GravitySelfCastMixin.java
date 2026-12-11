package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.GravitySelf;
import dev.tensura.aci.GravityArea;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.entity.magic.field.GravityField;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="io.github.manasmods.tensura.ability.skill.common.GravityFieldSkill",remap=false)
abstract class GravitySelfCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!GravitySelf.claim(actor,skill,key,mode)||!GravityArea.claim(actor,skill,key,mode))ci.cancel();
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original,
            ManasSkillInstance outer,LivingEntity caster,int key,int requested){
        if((GravitySelf.scoped(caster)||GravityArea.scoped(caster))&&(actor!=caster||skill!=outer||mode!=requested))return true;
        return GravitySelf.outOfEnergy(caster,skill,key,mode,
            ()->GravityArea.outOfEnergy(caster,skill,key,mode,()->original.call(actor,skill,mode)));
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"),require=2)
    private boolean aci$self(LivingEntity target,MobEffectInstance effect,Entity source,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(GravityArea.scoped(actor)||!GravitySelf.admit(actor,target,source,skill,key,mode,effect))return false;
        var accepted=original.call(target,effect,source);
        GravitySelf.observed(actor,target,effect,accepted);
        return accepted;
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;removeEffect(Lnet/minecraft/core/Holder;)Z"),require=2)
    private boolean aci$neverUncast(LivingEntity target,Holder<MobEffect> effect,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return !GravitySelf.scoped(actor)&&!GravityArea.scoped(actor)&&original.call(target,effect);
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/field/GravityField;remove()V"))
    private void aci$neverRemoveField(GravityField field,Operation<Void> original,ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(!GravitySelf.scoped(actor)&&!GravityArea.scoped(actor))original.call(field);
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),require=2)
    private boolean aci$neverPlaceField(Level world,Entity field,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return !GravitySelf.scoped(actor)&&GravityArea.spawn(world,field,actor,skill,key,mode,()->original.call(world,field));
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"),require=5)
    private void aci$cue(Level world,Player player,double x,double y,double z,SoundEvent sound,SoundSource category,
            float volume,float pitch,Operation<Void> original,ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(GravitySelf.cue(actor,world,skill,key,mode)&&GravityArea.cue(world,actor,skill,key,mode))original.call(world,player,x,y,z,sound,category,volume,pitch);
    }
}
