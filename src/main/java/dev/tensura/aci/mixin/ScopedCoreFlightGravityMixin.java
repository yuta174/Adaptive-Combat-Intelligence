package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreFlight;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets=ScopedCoreFlight.G,remap=false)
abstract class ScopedCoreFlightGravityMixin {
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private void aci$write(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedCoreFlight.move(a,x,y,z,()->stock.call(a,x,y,z));
    }
}
