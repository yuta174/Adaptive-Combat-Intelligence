package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.HeatWavePress;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.extra.HeatWaveSkill;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=HeatWaveSkill.class,remap=false)
abstract class HeatWaveCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!HeatWavePress.claim(actor,skill,key,mode))ci.cancel();
    }
    @Inject(method="onHeld",at=@At("HEAD"),cancellable=true)
    private void aci$noStormInsidePress(ManasSkillInstance skill,LivingEntity actor,int ticks,int mode,CallbackInfoReturnable<Boolean> cir){
        if(HeatWavePress.scoped(actor)||!dev.tensura.aci.ShizuHeatStorm.hold(actor,skill,ticks,mode))cir.setReturnValue(false);
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$stormDebit(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> orig){
        return dev.tensura.aci.ShizuHeatStorm.debit(a,i,mode,()->orig.call(a,i,mode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$debit(LivingEntity caster,ManasSkillInstance instance,int onMode,Operation<Boolean> original,
                             ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(HeatWavePress.scoped(actor)&&(caster!=actor||instance!=skill||onMode!=mode))return true;
        return HeatWavePress.debit(actor,skill,key,mode,()->original.call(caster,instance,onMode));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$insert(Level level,Entity entity,Operation<Boolean> original,
                               ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        return HeatWavePress.spawn(level,entity,actor,skill,key,mode,()->original.call(level,entity));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",
        target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void aci$sound(Level level,Player player,double x,double y,double z,SoundEvent cue,SoundSource source,float volume,float pitch,
                          Operation<Void> original,ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(HeatWavePress.cue(actor))original.call(level,player,x,y,z,cue,source,volume,pitch);
    }
}
