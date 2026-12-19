package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.DirectVoiceCannon;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(targets="io.github.manasmods.tensura.ability.skill.common.VoiceCannonSkill",remap=false)
abstract class VoiceCannonCastMixin {
    @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
    private void aci$claim(ManasSkillInstance skill,LivingEntity caster,int key,int mode,CallbackInfo ci){
        if(!DirectVoiceCannon.claim(caster,skill,mode))ci.cancel();
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
    private boolean aci$nativeDebit(LivingEntity actor,ManasSkillInstance skill,int mode,Operation<Boolean> original){
        return DirectVoiceCannon.debit(actor,skill,mode,()->original.call(actor,skill,mode));
    }

    @Inject(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;setCoolDown(II)V"),cancellable=true)
    private void aci$afterMastery(ManasSkillInstance skill,LivingEntity caster,int key,int mode,CallbackInfo ci){
        if(!DirectVoiceCannon.afterMastery(caster,skill,mode))ci.cancel();
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
    private List<LivingEntity> aci$singleCandidate(Level level,Class<LivingEntity> type,AABB bounds,
            Predicate<? super LivingEntity> filter,Operation<List<LivingEntity>> original,
            ManasSkillInstance skill,LivingEntity caster,int key,int mode){
        var scoped=DirectVoiceCannon.recipients(level,bounds,filter,caster,skill,mode);
        return scoped==null?original.call(level,type,bounds,filter):scoped;
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean aci$nativeDamage(LivingEntity victim,DamageSource source,float damage,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity caster,int key,int mode){
        if(!DirectVoiceCannon.scoped(caster))return original.call(victim,source,damage);
        if(!DirectVoiceCannon.permitDamage(caster,victim,skill,mode,damage))return false;
        float health=victim.getHealth();
        double spirit=DirectVoiceCannon.spirit(victim);
        boolean result=original.call(victim,source,damage);
        DirectVoiceCannon.observe(caster,victim,skill,health,spirit);
        return result;
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/storage/effect/EffectStorage;setCameraShake(Lnet/minecraft/world/entity/LivingEntity;FI)V"))
    private void aci$shake(LivingEntity victim,float amount,int time,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity caster,int key,int mode){
        if(DirectVoiceCannon.permitShake(caster,victim,skill,mode))original.call(victim,amount,time);
    }

    @WrapOperation(method="onPressed",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/particle/TensuraParticleHelper;spawnServerParticles(Lnet/minecraft/world/level/Level;Lnet/minecraft/core/particles/ParticleOptions;DDD)V"))
    private void aci$particle(Level world,ParticleOptions particle,double x,double y,double z,Operation<Void> original,
            ManasSkillInstance skill,LivingEntity caster,int key,int mode){
        if(DirectVoiceCannon.permitParticle(world,x,y,z,caster,skill,mode))original.call(world,particle,x,y,z);
    }
}
