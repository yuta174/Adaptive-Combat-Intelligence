package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.SerpentWindRepel;
import java.util.List;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(Explosion.class)
abstract class SerpentWindExplosionMixin{
 @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/EventHooks;onExplosionDetonate(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/Explosion;Ljava/util/List;D)V",remap=false))
 private void aci$nativeTargets(Level l,Explosion x,List<Entity> es,double radius,Operation<Void> base){
  SerpentWindRepel.detonate(l,x,es,()->base.call(l,x,es,radius));
 }
 @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/EventHooks;getExplosionKnockback(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/level/Explosion;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;",remap=false))
 private Vec3 aci$nativePush(Level l,Explosion x,Entity e,Vec3 motion,Operation<Vec3> base){
  return SerpentWindRepel.knockback(l,x,e,motion,()->base.call(l,x,e,motion));
 }
 @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;setDeltaMovement(Lnet/minecraft/world/phys/Vec3;)V"))
 private void aci$scopeMotion(Entity e,Vec3 motion,Operation<Void> base){
  if(SerpentWindRepel.motion((Explosion)(Object)this,e,motion))base.call(e,motion);
 }
 @WrapOperation(method="explode",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
 private boolean aci$guardDamage(Entity e,DamageSource d,float hp,Operation<Boolean> base){
  return !SerpentWindRepel.noDamage((Explosion)(Object)this)&&base.call(e,d,hp);
 }
}
