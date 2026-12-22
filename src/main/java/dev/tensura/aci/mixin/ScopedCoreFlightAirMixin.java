package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedCoreFlight;
import dev.tensura.aci.ScopedChargedFlight;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets=ScopedCoreFlight.A,remap=false)
abstract class ScopedCoreFlightAirMixin {
    @WrapOperation(method={"onPressed","onHeld","onRelease"},require=6,
        at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setNoGravity(Z)V"))
    private void aci$lease(LivingEntity a,boolean value,Operation<Void> stock){
        ScopedCoreFlight.gravity(a,value,()->stock.call(a,value));
    }
    @WrapOperation(method="onHeld",at=@At(value="INVOKE",target="Lio/github/manasmods/tensura/ability/battlewill/utility/AirFlightArt;pushForwardAtStaticSpeed(Lnet/minecraft/world/entity/LivingEntity;F)V"))
    private void aci$push(LivingEntity a,float force,Operation<Void> stock){
        ScopedCoreFlight.airPush(a,force,()->stock.call(a,force));
    }
    @WrapOperation(method="pushForwardAtStaticSpeed",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;setDeltaMovement(DDD)V"))
    private static void aci$write(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        if(ScopedChargedFlight.move(a,x,y,z))ScopedCoreFlight.move(a,x,y,z,()->stock.call(a,x,y,z));
    }
}
