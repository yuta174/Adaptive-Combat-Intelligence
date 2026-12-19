package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.GRAVITY+"WeightlessZoneMagic",remap=false)
public abstract class ScopedGravityChantsZoneAimMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/gravity/GravityMagic;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$trackAim(ServerLevel w,LivingEntity a,double ray,Operation<Vec3> stock){
        return GrimoireBursts.gravityZoneAim(w,a,ray,()->stock.call(w,a,ray));
    }
}
