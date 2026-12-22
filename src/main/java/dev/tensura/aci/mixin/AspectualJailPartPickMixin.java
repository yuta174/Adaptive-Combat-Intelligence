package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierPart;
import io.github.manasmods.tensura.entity.template.TensuraPartEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=TensuraPartEntity.class,remap=false)
abstract class AspectualJailPartPickMixin {
    @Inject(method="isPickable",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noUnscopedProjectileSurface(CallbackInfoReturnable<Boolean> cir){
        if((Object)this instanceof BarrierPart p&&(ScopedAspectualJails.marked(p.getBarrier())||dev.tensura.aci.ScopedFlameJails.marked(p.getBarrier())))cir.setReturnValue(false);
    }
}
