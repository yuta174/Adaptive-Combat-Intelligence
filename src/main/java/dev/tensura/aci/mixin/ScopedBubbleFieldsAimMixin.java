package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo
@Mixin(targets={GrimoireBursts.BUBBLE+"SeaOfFoamMagic",GrimoireBursts.BUBBLE+"AbyssalBubbleMagic"},remap=false)
public abstract class ScopedBubbleFieldsAimMixin {
    @WrapOperation(method="cast",at=@At(value="INVOKE",
        target="Lcom/github/hvnbael/trnightmare/ability/magic/earth/wood/WoodMagic;aimPoint(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;D)Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 aci$originalPoint(ServerLevel w,LivingEntity a,double r,Operation<Vec3> stock){
        return GrimoireBursts.bubbleGround(w,a,r,()->stock.call(w,a,r));
    }
}
