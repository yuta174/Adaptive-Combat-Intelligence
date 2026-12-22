package dev.tensura.aci.mixin;
import dev.tensura.aci.ShizuArrowBarrier;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.*;
import org.spongepowered.asm.mixin.*;
@Mixin(value=AbstractArrow.class,remap=false)
abstract class ShizuBarrierArrowMixin {
    @Shadow protected abstract boolean canHitEntity(Entity e);
    @WrapMethod(method="findHitEntity")
    private EntityHitResult aci$considerNativeFace(Vec3 from,Vec3 to,Operation<EntityHitResult> orig){
        return ShizuArrowBarrier.intercept((AbstractArrow)(Object)this,from,to,(p,q)->orig.call(p,q),this::canHitEntity);
    }
    @WrapMethod(method="onHitEntity")
    private void aci$oneNativeHit(EntityHitResult hit,Operation<Void> orig){
        ShizuArrowBarrier.impact((AbstractArrow)(Object)this,hit,()->orig.call(hit));
    }
}
