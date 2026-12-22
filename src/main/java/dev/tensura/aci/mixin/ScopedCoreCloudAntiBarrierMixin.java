package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedCoreClouds;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierEntity;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value=BarrierEntity.class,remap=false)
abstract class ScopedCoreCloudAntiBarrierMixin {
    @WrapMethod(method="canHitEntity")
    private boolean aci$oneTarget(Entity e,Operation<Boolean> operation){
        return ScopedCoreClouds.allow((Entity)(Object)this,e)&&operation.call(e);
    }
    @WrapMethod(method="blockBuilding")
    private boolean aci$neverPreventConstruction(Operation<Boolean> operation){
        return !ScopedCoreClouds.markedAnti((Entity)(Object)this)&&operation.call();
    }
    @WrapMethod(method="canWalkThrough(Lnet/minecraft/world/entity/Entity;)Z")
    private boolean aci$notAMovementWall(Entity e,Operation<Boolean> operation){
        return ScopedCoreClouds.markedAnti((Entity)(Object)this)||operation.call(e);
    }
    @WrapMethod(method="canWalkThrough()Z")
    private boolean aci$notAPhysicsBarrier(Operation<Boolean> operation){
        return ScopedCoreClouds.markedAnti((Entity)(Object)this)||operation.call();
    }
}
