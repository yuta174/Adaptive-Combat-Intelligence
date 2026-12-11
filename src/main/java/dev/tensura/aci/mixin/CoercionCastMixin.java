package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DirectCoercion;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="io.github.manasmods.tensura.ability.skill.common.CoercionSkill",remap=false)
abstract class CoercionCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!DirectCoercion.claim(actor,skill,mode))ci.cancel();
    }
    @Inject(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;getEyePosition()Lnet/minecraft/world/phys/Vec3;",ordinal=0),cancellable=true)
    private void aci$afterDebit(ManasSkillInstance skill,LivingEntity actor,int key,int mode,CallbackInfo ci){
        if(!DirectCoercion.planAfterDebit(actor,skill,mode))ci.cancel();
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$recipients(Level level,Class<LivingEntity> type,AABB box,Predicate<? super LivingEntity> filter,
            Operation<List<LivingEntity>> original,ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        var controlled=DirectCoercion.recipients(level,box,filter,actor,skill,mode);
        return controlled==null?original.call(level,type,box,filter):controlled;
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/particle/TensuraParticleHelper;spawnServerParticles(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/particles/ParticleOptions;DDD)V"))
    private void aci$particle(Level level,ParticleOptions particle,double x,double y,double z,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(!DirectCoercion.scoped(actor)||DirectCoercion.particle(level,new Vec3(x,y,z),actor,skill,mode))original.call(level,particle,x,y,z);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/effect/EffectStorage;setCameraShake(Lnet/minecraft/world/entity/LivingEntity;FI)V"))
    private void aci$camera(LivingEntity victim,float intensity,int time,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(DirectCoercion.effect(actor,victim,skill,mode))original.call(victim,intensity,time);
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IIZZZLjava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$fear(LivingEntity victim,Holder<MobEffect> effect,int duration,int amp,boolean ambient,boolean particles,
            boolean icon,UUID owner,ManasSkill source,int sourceMode,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(!DirectCoercion.admitStatus(actor,victim,skill,mode,effect,amp,duration,true))return false;
        var result=original.call(victim,effect,duration,amp,ambient,particles,icon,owner,source,sourceMode);
        DirectCoercion.recordStatus(actor,victim,true,result);
        return result;
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean aci$weakness(LivingEntity victim,MobEffectInstance effect,Entity source,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        if(!DirectCoercion.admitStatus(actor,victim,skill,mode,effect.getEffect(),effect.getAmplifier(),effect.getDuration(),false))return false;
        boolean result=original.call(victim,effect,source);
        DirectCoercion.recordStatus(actor,victim,false,result);
        return result;
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/extra/HakiSkill;hakiPush(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/Entity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)V"))
    private void aci$push(LivingEntity victim,Entity source,ManasSkillInstance i,int amp,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int mode){
        DirectCoercion.push(actor,victim,skill,mode,amp,()->original.call(victim,source,i,amp));
    }
    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"))
    private void aci$cooldown(ManasSkillInstance instance,int time,int mode,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity actor,int key,int ignored){
        if(DirectCoercion.finish(actor,skill,mode,time))original.call(instance,time,mode);
    }
}
