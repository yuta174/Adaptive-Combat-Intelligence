package dev.tensura.aci.mixin;
import dev.tensura.aci.DirewolfRally;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Mob.class)
abstract class DirewolfRallyTargetMixin {
 @Inject(method="setTarget",at=@At("HEAD"),cancellable=true)
 private void aci$permitOne(LivingEntity t,CallbackInfo ci){
  if(!DirewolfRally.entering((Mob)(Object)this,t))ci.cancel();
 }
 @Redirect(method="setTarget",at=@At(value="INVOKE",target="Lnet/neoforged/neoforge/event/entity/living/LivingChangeTargetEvent;getNewAboutToBeSetTarget()Lnet/minecraft/world/entity/LivingEntity;",remap=false))
 private LivingEntity aci$permitOnlyOriginal(LivingChangeTargetEvent event){
  return DirewolfRally.filterResult((Mob)(Object)this,event.getNewAboutToBeSetTarget());
 }
}
