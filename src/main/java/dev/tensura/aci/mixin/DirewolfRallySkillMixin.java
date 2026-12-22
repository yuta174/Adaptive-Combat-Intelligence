package dev.tensura.aci.mixin;
import dev.tensura.aci.DirewolfRally;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.common.ThoughtCommunicationSkill;
import io.github.manasmods.tensura.util.ObjectSelectionHelper;
import io.github.manasmods.tensura.util.SubordinateHelper;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=ThoughtCommunicationSkill.class,remap=false)
abstract class DirewolfRallySkillMixin {
 @Inject(method="onPressed",at=@At("HEAD"),cancellable=true)
 private void aci$input(ManasSkillInstance i,LivingEntity a,int key,int mode,CallbackInfo ci){
  if(!DirewolfRally.press(a,i,key,mode))ci.cancel();
 }
 @Redirect(method="movementTelepathy",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/ObjectSelectionHelper;getTargetingEntity(Lnet/minecraft/world/entity/LivingEntity;DZZ)Lnet/minecraft/world/entity/LivingEntity;"))
 private static LivingEntity aci$original(LivingEntity a,double reach,boolean x,boolean y){
  return DirewolfRally.select(a,ObjectSelectionHelper.getTargetingEntity(a,reach,x,y));
 }
 @Redirect(method="movementTelepathy",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/skill/common/ThoughtCommunicationSkill;attackCommand(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;D)Z"))
 private static boolean aci$nativeCommand(Entity center,LivingEntity a,LivingEntity t,double range){
  return DirewolfRally.nativeCommand(center,a,t,range,()->ThoughtCommunicationSkill.attackCommand(center,a,t,range));
 }
 @Redirect(method="attackCommand",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;)Ljava/util/List;"))
 private static <T extends Entity> List<T> aci$singleFollower(Level level,Class<T> type,AABB box,Predicate<? super T> test,
                                            Entity center,LivingEntity a,LivingEntity t,double range){
  return DirewolfRally.scopedList(type,level.getEntitiesOfClass(type,box,test),a);
 }
 @Redirect(method="attackCommand",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Mob;setTarget(Lnet/minecraft/world/entity/LivingEntity;)V"))
 private static void aci$target(Mob f,LivingEntity target,Entity center,LivingEntity a,LivingEntity t,double range){
  DirewolfRally.assign(f,target,a,()->f.setTarget(target));
 }
 @Redirect(method="attackCommand",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/SubordinateHelper;setFollow(Lnet/minecraft/world/entity/Mob;)V"))
 private static void aci$follow(Mob f,Entity center,LivingEntity a,LivingEntity t,double range){
  DirewolfRally.follow(f,a,()->SubordinateHelper.setFollow(f));
 }
}
