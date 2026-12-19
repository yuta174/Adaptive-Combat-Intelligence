package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets=GrimoireBursts.VOID+"VoidRayMagic",remap=false)
public abstract class ScopedVoidMagicAimVoidRayMagic {
    private static final String M="Lcom/github/hvnbael/trnightmare/ability/magic/voidmagic/VoidRayMagic";
    @WrapOperation(method="cast",at=@At(value="INVOKE",
        target=M+";aimPoint(Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$chosen(LivingEntity a,double r,Operation<Vec3> stock){return GrimoireBursts.voidPoint(a,r,()->stock.call(a,r));}
    @WrapOperation(method="cast",at=@At(value="INVOKE",
        target="Lnet/minecraft/server/level/ServerLevel;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
    private BlockHitResult aci$noWallRift(ServerLevel w,ClipContext clip,Operation<BlockHitResult> stock){
        return GrimoireBursts.voidClip(w,()->stock.call(w,clip));
    }
}
