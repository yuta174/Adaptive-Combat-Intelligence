package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.tensura.aci.AspectualJailBodyRules;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierPart;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Only the actual original actor reaches Tensura's native part-side collision predicate. */
@Mixin(value=Entity.class,remap=false)
abstract class AspectualJailCollisionQueryMixin {
    @WrapOperation(method="canCollideWith",at=@At(value="INVOKE",target="Lnet/minecraft/world/entity/Entity;canBeCollidedWith()Z"),require=1)
    private boolean aci$recoverOriginalNativeHull(Entity surface,Operation<Boolean> stock){
        if(surface instanceof BarrierPart part&&ScopedAspectualJails.marked(part.getBarrier())){
            // Vanilla checks this first; a false result otherwise bypasses the pinned Tensura reverse
            // BarrierPart.canCollideWith check entirely. Preserve the stock same-vehicle and part checks.
            var body=part.getBarrier();
            return AspectualJailBodyRules.physicalTarget(body,(Entity)(Object)this)&&!body.canWalkThrough();
        }
        if(surface instanceof BarrierPart part&&dev.tensura.aci.ScopedFlameJails.marked(part.getBarrier())){
            var body=part.getBarrier();return dev.tensura.aci.ScopedFlameJailBodyRules.physicalTarget(body,(Entity)(Object)this)&&!body.canWalkThrough();
        }
        return stock.call(surface);
    }
}
