package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.ScopedVoidRoutes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
@Pseudo @Mixin(targets=ScopedVoidRoutes.PREFIX+"VoidGateMagic",remap=false)
abstract class ScopedNightmareVoidGateMixin implements ScopedVoidRoutes.SkillHook {
    @WrapOperation(method="cast",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z"))
    private boolean aci$leaseFloor(ServerLevel w,Entity a,AABB box,Operation<Boolean> stock){
        return ScopedVoidRoutes.gateBox(w,a,box,()->stock.call(w,a,box));
    }
    @WrapOperation(method="cast",require=1,at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/LivingEntity;teleportTo(DDD)V"))
    private void aci$originalRetreat(LivingEntity a,double x,double y,double z,Operation<Void> stock){
        ScopedVoidRoutes.gateMove(a,x,y,z,()->stock.call(a,x,y,z));
    }
}
