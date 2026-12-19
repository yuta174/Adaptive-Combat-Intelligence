package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GnomeStorm;
import io.github.manasmods.tensura.entity.magic.barrier.*;
import java.util.List;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=BarrierEntity.class,remap=false)
abstract class GnomeStormBarrierMixin{
 @WrapOperation(method="spawnLastingBarrier",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;DD)Z"))
 private static boolean aci$guardUpkeep(LivingEntity actor,double ap,double mp,Operation<Boolean> n){
  return dev.tensura.aci.ShizuHeatStorm.helper(actor,ap,mp,()->GnomeStorm.upkeep(actor,ap,mp,()->n.call(actor,ap,mp)));
 }
 @WrapOperation(method="spawnLastingBarrier",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
 private static boolean aci$scopeInsertion(Level l,Entity e,Operation<Boolean> n){return dev.tensura.aci.ShizuHeatStorm.spawn(l,e,()->GnomeStorm.spawn(l,e,()->n.call(l,e)));}
 @Inject(method="applyEffect",at=@At("HEAD"),cancellable=true)
 private void aci$finalHeatRecipient(LivingEntity target,org.spongepowered.asm.mixin.injection.callback.CallbackInfo c){
  if((Object)this instanceof HeatStormEntity f&&dev.tensura.aci.ShizuHeatStorm.marked(f)&&!dev.tensura.aci.ShizuHeatStorm.mayContact(f,target))c.cancel();
 }
 @Inject(method="getAffectedEntities",at=@At("HEAD"),cancellable=true)
 private void aci$oneStormContact(CallbackInfoReturnable<List<LivingEntity>> c){
  if((Object)this instanceof EarthStormEntity f&&GnomeStorm.marked(f))c.setReturnValue(GnomeStorm.fieldRecipients(f));
  else if((Object)this instanceof HeatStormEntity f&&dev.tensura.aci.ShizuHeatStorm.marked(f))c.setReturnValue(dev.tensura.aci.ShizuHeatStorm.recipients(f));
 }
}
