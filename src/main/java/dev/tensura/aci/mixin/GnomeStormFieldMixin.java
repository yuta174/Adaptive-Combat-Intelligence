package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GnomeStorm;
import io.github.manasmods.tensura.entity.magic.barrier.EarthStormEntity;
import net.minecraft.world.entity.*;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=EarthStormEntity.class,remap=false)
abstract class GnomeStormFieldMixin{
 @Inject(method="tick",at=@At("HEAD"),cancellable=true)
 private void aci$endUncommitted(CallbackInfo c){
  var f=(EarthStormEntity)(Object)this;
  if(!GnomeStorm.fieldTick(f)){f.discard();c.cancel();}
 }
 @Inject(method="applyEffect",at=@At("HEAD"),cancellable=true)
 private void aci$excludeBystanders(LivingEntity t,CallbackInfo c){
  if(!GnomeStorm.recipient((EarthStormEntity)(Object)this,t))c.cancel();
 }
 @WrapOperation(method="spawnStoneSpike",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
 private boolean aci$scopeStone(Level l,Entity e,Operation<Boolean> n,Entity actor,LivingEntity foe){
  return GnomeStorm.stone((EarthStormEntity)(Object)this,l,e,foe,()->n.call(l,e));
 }
}
