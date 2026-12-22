package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.XzsSovereignRays;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

@Pseudo @Mixin(targets="com.maxime.infernoskills.server.SovereignRaysServer",remap=false)
abstract class XzsSovereignRaysFxMixin implements XzsSovereignRays.ScopedFx {
 @WrapMethod(method="tick")
 private boolean aci$tick(Operation<Boolean> original){return XzsSovereignRays.tick(this,()->original.call());}
 @WrapMethod(method="release")
 private void aci$release(Operation<Void> original){XzsSovereignRays.release(this,()->original.call());}
 @WrapOperation(method={"release","reaim"},at=@At(value="INVOKE",target="Lnet/minecraft/server/level/ServerLevel;clip(Lnet/minecraft/world/level/ClipContext;)Lnet/minecraft/world/phys/BlockHitResult;"))
 private BlockHitResult aci$clip(ServerLevel w,ClipContext p,Operation<BlockHitResult> original){
    return XzsSovereignRays.clip(this,w,p,()->original.call(w,p));
 }
 @WrapOperation(method={"aimed","fire"},at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/server/SovereignRaysServer;enemiesIn(Lnet/minecraft/world/phys/AABB;)Ljava/util/List;"))
 private List<LivingEntity> aci$find(@Coerce Object o,AABB bounds,Operation<List<LivingEntity>> original){
    return XzsSovereignRays.select(o,original.call(o,bounds));
 }
 @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/server/SovereignRaysServer;burn(Lnet/minecraft/world/entity/LivingEntity;FI)Z"))
 private boolean aci$burn(@Coerce Object o,LivingEntity t,float amount,int seconds,Operation<Boolean> original){
    return XzsSovereignRays.allowed(o,t)&&original.call(o,t,amount,seconds);
 }
 @WrapOperation(method="fire",at=@At(value="INVOKE",target="Lcom/maxime/infernoskills/architect/ArchitectServer;hitWard(Lcom/maxime/infernoskills/architect/Ward;FLnet/minecraft/world/phys/Vec3;)V"))
 private void aci$ward(@Coerce Object w,float amount,Vec3 point,Operation<Void> original){
    if(XzsSovereignRays.wardWrite(this))original.call(w,amount,point);
 }
}
