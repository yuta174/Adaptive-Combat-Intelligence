package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ArchMagicSense;
import dev.tensura.aci.EndermanShadowVeil;
import dev.tensura.aci.ScopedMurderer;
import java.util.List;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import io.github.manasmods.tensura.util.SubordinateHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=SubordinateHelper.class,remap=false)
abstract class ArchSenseConcealmentMixin {
 @WrapOperation(method="presenceConcealing",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;getEntitiesOfClass(Ljava/lang/Class;Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
 private static List<Mob> aci$exactWatcher(Level l,Class<Mob> type,AABB area,Operation<List<Mob>> op,LivingEntity a,double radius){
  return EndermanShadowVeil.find(type,area,a,()->op.call(l,type,area));
 }
 @WrapOperation(method="presenceConcealing",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/SubordinateHelper;removeTarget(Lnet/minecraft/world/entity/Mob;)V"))
 private static void aci$trySense(Mob watcher,Operation<Void> nativeClear,LivingEntity concealed,double radius){
  ScopedMurderer.clear(concealed,watcher,radius,()->{
    if(!ArchMagicSense.defend(watcher,concealed,radius))nativeClear.call(watcher);
  });
 }
}
