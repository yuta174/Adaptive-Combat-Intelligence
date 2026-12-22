package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.simplygray.tensuraaddon.entity.SkillFxEntity;
import dev.tensura.aci.ScopedAscensionHalo;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;

@Pseudo @Mixin(targets="com.simplygray.tensuraaddon.skill.JudgementRaySkill",remap=false)
public abstract class ScopedAscensionHaloRayMixin {
 @WrapOperation(method="cast(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)V",at=@At(value="INVOKE",
    target="Lcom/simplygray/tensuraaddon/entity/SkillFxEntity;strikeAt(ILjava/lang/Runnable;)Lcom/simplygray/tensuraaddon/entity/SkillFxEntity;"))
 private static SkillFxEntity aci$ownBody(SkillFxEntity e,int ticks,Runnable action,Operation<SkillFxEntity> original,LivingEntity caster,LivingEntity target,float dmg) {
  return original.call(e,ticks,ScopedAscensionHalo.bind(ScopedAscensionHalo.RAY,caster,target,dmg,e,e.owner(),e.target(),e.point(),e.kind().name(),ticks,action));
 }
 @WrapOperation(method="land",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
 private static <T extends Entity> List<T> aci$nativeTargets(Level w,Class<T> type,AABB box,Predicate<? super T> p,Operation<List<T>> original,LivingEntity a,Vec3 center,float d,double h,double v){
  return ScopedAscensionHalo.targets(a,()->original.call(w,type,box,p));
 }
 @WrapOperation(method="land",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
 private static boolean aci$nativeHit(LivingEntity victim,DamageSource s,float amount,Operation<Boolean> original,LivingEntity a,Vec3 center,float d,double h,double v){
  return ScopedAscensionHalo.mayHit(a,victim)&&original.call(victim,s,amount);
 }
}
