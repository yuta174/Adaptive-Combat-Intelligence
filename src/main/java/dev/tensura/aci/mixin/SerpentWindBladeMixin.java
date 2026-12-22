package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.SerpentWindBlade;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.wind.WindBladeMagic;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=WindBladeMagic.class,remap=false)
abstract class SerpentWindBladeMixin {
 @Inject(method="onRelease",at=@At("HEAD"),cancellable=true)
 private void aci$oneNaturalRelease(ManasSkillInstance i,LivingEntity a,int ticks,int key,int mode,CallbackInfo ci){
  if(!SerpentWindBlade.enters(a,i,ticks,mode))ci.cancel();
 }
 @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;I)Z"))
 private boolean aci$paidOnce(LivingEntity a,ManasSkillInstance i,int m,Operation<Boolean> call){return SerpentWindBlade.cost(a,i,m,()->call.call(a,i,m));}
 @WrapOperation(method="onRelease",at=@At(value="INVOKE",target="Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
 private boolean aci$singleNativeSpawn(Level l,Entity e,Operation<Boolean> call,ManasSkillInstance i,LivingEntity a,int held,int key,int mode){
  return SerpentWindBlade.spawn(l,e,a,i,()->call.call(l,e));
 }
}
