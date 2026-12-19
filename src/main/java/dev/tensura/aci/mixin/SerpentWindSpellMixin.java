package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.SerpentWindRepel;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.WindMagic;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.*;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=WindMagic.class,remap=false)
abstract class SerpentWindSpellMixin{
 @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
 private boolean aci$windCost(LivingEntity a,ManasSkillInstance i,int mode,Operation<Boolean> base){return SerpentWindRepel.debit(a,i,mode,()->base.call(a,i,mode));}
 @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;explode(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;Lnet/minecraft/world/level/ExplosionDamageCalculator;DDDFZLnet/minecraft/world/level/Level$ExplosionInteraction;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/particles/ParticleOptions;Lnet/minecraft/core/Holder;)Lnet/minecraft/world/level/Explosion;"))
 private Explosion aci$windBlast(Level l,Entity source,DamageSource d,ExplosionDamageCalculator calc,double x,double y,double z,float power,boolean fire,
  Level.ExplosionInteraction interaction,ParticleOptions small,ParticleOptions large,Holder<SoundEvent> sound,Operation<Explosion> base,
  ManasSkillInstance i,LivingEntity actor,int duration,int key,int mode){
  return SerpentWindRepel.launch(actor,l,source,x,y,z,power,fire,interaction,
   ()->base.call(l,source,d,calc,x,y,z,power,fire,Level.ExplosionInteraction.NONE,small,large,sound),
   ()->base.call(l,source,d,calc,x,y,z,power,fire,interaction,small,large,sound));
 }
}
