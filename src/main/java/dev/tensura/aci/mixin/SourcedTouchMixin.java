package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.TouchContact;
import io.github.manasmods.manascore.network.api.util.Changeable;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.manascore.skill.api.ManasSkill;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets={"io.github.manasmods.tensura.ability.skill.common.PoisonSkill",
    "io.github.manasmods.tensura.ability.skill.common.CorrosionSkill"},remap=false)
abstract class SourcedTouchMixin {
    @WrapMethod(method="onTouchEntity")
    private boolean aci$nativeContact(ManasSkillInstance skill,LivingEntity caster,LivingEntity victim,DamageSource source,
            Changeable<Float> amount,Operation<Boolean> original){
        return TouchContact.invoke(caster,victim,skill,source,amount,()->original.call(skill,caster,victim,source,amount));
    }

    @WrapOperation(method="onTouchEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/effect/template/TensuraMobEffect;addEffect(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/core/Holder;IIZZZLjava/util/UUID;Lio/github/manasmods/manascore/skill/api/ManasSkill;I)Z"))
    private boolean aci$apply(LivingEntity victim,Holder<MobEffect> effect,int duration,int amp,boolean ambient,
            boolean visible,boolean icon,UUID owner,ManasSkill source,int mode,Operation<Boolean> original,
            ManasSkillInstance skill,LivingEntity caster,LivingEntity expected,DamageSource damage,Changeable<Float> amount){
        if(!TouchContact.permitSourcedEffect(caster,victim,skill,effect,duration,amp,owner,source,mode))return false;
        boolean changed=TouchContact.applySourcedHelper(caster,victim,skill,effect,
            ()->original.call(victim,effect,duration,amp,ambient,visible,icon,owner,source,mode));
        TouchContact.observeEffect(caster,victim,skill,changed);
        return changed;
    }

    @WrapOperation(method="onTouchEntity",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;DDDLnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"))
    private void aci$sound(Level world,Player player,double x,double y,double z,SoundEvent sound,SoundSource category,
            float volume,float pitch,Operation<Void> original,ManasSkillInstance skill,LivingEntity caster,
            LivingEntity victim,DamageSource source,Changeable<Float> amount){
        if(TouchContact.permitSecondary(caster,victim,skill))original.call(world,player,x,y,z,sound,category,volume,pitch);
    }

    @WrapOperation(method="onTouchEntity",at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;sendParticles(Lnet/minecraft/core/particles/ParticleOptions;DDDIDDDD)I"))
    private int aci$particles(ServerLevel world,ParticleOptions particles,double x,double y,double z,int count,
            double dx,double dy,double dz,double speed,Operation<Integer> original,ManasSkillInstance skill,
            LivingEntity caster,LivingEntity victim,DamageSource source,Changeable<Float> amount){
        return TouchContact.permitSecondary(caster,victim,skill)?original.call(world,particles,x,y,z,count,dx,dy,dz,speed):0;
    }

    @WrapOperation(method="onTouchEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;getOrCreateTag()Lnet/minecraft/nbt/CompoundTag;"))
    private CompoundTag aci$tag(ManasSkillInstance instance,Operation<CompoundTag> original,ManasSkillInstance skill,
            LivingEntity caster,LivingEntity victim,DamageSource source,Changeable<Float> amount){
        return TouchContact.permitSecondary(caster,victim,skill)?original.call(instance):new CompoundTag();
    }

    @WrapOperation(method="onTouchEntity",at=@At(value="INVOKE",target="Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;addMasteryPoint(Lnet/minecraft/world/entity/LivingEntity;)V"))
    private void aci$mastery(ManasSkillInstance instance,LivingEntity actor,Operation<Void> original,ManasSkillInstance skill,
            LivingEntity caster,LivingEntity victim,DamageSource source,Changeable<Float> amount){
        if(TouchContact.permitSecondary(caster,victim,skill))original.call(instance,actor);
    }

    @WrapOperation(method="onTouchEntity",at=@At(value="INVOKE",target="Lnet/minecraft/nbt/CompoundTag;putInt(Ljava/lang/String;I)V"))
    private void aci$tally(CompoundTag tag,String key,int tally,Operation<Void> original,ManasSkillInstance skill,
            LivingEntity caster,LivingEntity victim,DamageSource source,Changeable<Float> amount){
        if(TouchContact.permitSecondary(caster,victim,skill))original.call(tag,key,tally);
    }
}
