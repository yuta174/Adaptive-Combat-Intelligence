package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import com.mojang.datafixers.util.Pair;
import dev.tensura.aci.GnomeStorm;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.magic.spiritual.earth.EarthStormMagic;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import net.minecraft.world.entity.*;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
@Mixin(value=EarthStormMagic.class,remap=false)
abstract class GnomeStormMagicMixin{
 @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/util/EnergyHelper;isOutOfEnergy(Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;IF)Z"))
 private boolean aci$verifyEnergy(LivingEntity actor,ManasSkillInstance skill,int mode,float factor,Operation<Boolean> n){
  return GnomeStorm.fractionalCharge(actor,skill,mode,factor,()->n.call(actor,skill,mode,factor));
 }
 @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/barrier/BarrierEntity;spawnLastingBarrier(Lnet/minecraft/world/entity/EntityType;FFFIFLnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/entity/LivingEntity;Lio/github/manasmods/manascore/skill/api/ManasSkillInstance;ILcom/mojang/datafixers/util/Pair;Lcom/mojang/datafixers/util/Pair;I)V"))
 private void aci$verifyShape(EntityType<? extends BarrierEntity> type,float damage,float radius,float cross,int life,float hp,
    Vec3 at,LivingEntity actor,ManasSkillInstance skill,int mode,Pair<Double,Double> cost,Pair<Double,Double> upkeep,int tick,Operation<Void> n){
  GnomeStorm.barrier(actor,skill,mode,tick,at,()->n.call(type,damage,radius,cross,life,hp,at,actor,skill,mode,cost,upkeep,tick));
 }
}
