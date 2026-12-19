package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedChantedSteel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets={ScopedChantedSteel.PKG+"BladeRainMagic",ScopedChantedSteel.PKG+"SteelThornFieldMagic"},remap=false)
public abstract class ScopedSteelExtensionAimMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/steel/SteelMagic;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$originalGround(ServerLevel w,LivingEntity a,double range,Operation<Vec3> op){
        return ScopedChantedSteel.extAim(w,a,range,()->op.call(w,a,range));
    }
}
