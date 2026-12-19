package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ShizuHeatStorm;
import io.github.manasmods.tensura.entity.magic.barrier.HeatStormEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value=HeatStormEntity.class,remap=false)
abstract class HeatStormScopeMixin {
 @WrapOperation(method="tick",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/entity/magic/barrier/HeatStormEntity;shouldGrief()Z"))
 private boolean aci$noTerrain(HeatStormEntity f,Operation<Boolean> orig){return !ShizuHeatStorm.marked(f)&&orig.call(f);}
 @WrapMethod(method="tick")
 private void aci$leasedStormTick(Operation<Void> orig){ShizuHeatStorm.fieldTick((HeatStormEntity)(Object)this,()->orig.call());}
}
