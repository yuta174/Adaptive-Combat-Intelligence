package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.ScopedTempoField;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo @Mixin(targets=ScopedTempoField.TYPE,remap=false)
abstract class ScopedTempoFieldAimMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target=
        "Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"),require=1)
    private Vec3 aci$tempoAim(ServerLevel w,LivingEntity a,double range,Operation<Vec3> stock){
        return ScopedTempoField.aim(w,a,range,()->stock.call(w,a,range));
    }
}
