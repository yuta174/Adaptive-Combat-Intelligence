package dev.tensura.aci.mixin;

import dev.tensura.aci.AspectualJailBodyRules;
import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.tensura.entity.magic.barrier.BarrierPart;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value=BarrierPart.class,remap=false)
abstract class AspectualJailPartMixin implements ScopedAspectualJails.PartHook {
    @Inject(method="canCollideWith",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$originalCollision(Entity entrant,CallbackInfoReturnable<Boolean> cir){
        var body=((BarrierPart)(Object)this).getBarrier();
        if(ScopedAspectualJails.marked(body)&&!AspectualJailBodyRules.physicalTarget(body,entrant)
            ||dev.tensura.aci.ScopedFlameJails.marked(body)&&!dev.tensura.aci.ScopedFlameJailBodyRules.physicalTarget(body,entrant))cir.setReturnValue(false);
    }
    @Inject(method={"canBeCollidedWith","isPushable"},at=@At("HEAD"),cancellable=true,require=2)
    private void aci$noContextFreeSolidHull(CallbackInfoReturnable<Boolean> cir){
        if(ScopedAspectualJails.marked(((BarrierPart)(Object)this).getBarrier())||dev.tensura.aci.ScopedFlameJails.marked(((BarrierPart)(Object)this).getBarrier()))cir.setReturnValue(false);
    }
    @Inject(method="push",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noBystanderPush(Entity entrant,CallbackInfo ci){
        var body=((BarrierPart)(Object)this).getBarrier();
        if(ScopedAspectualJails.marked(body)&&!AspectualJailBodyRules.physicalTarget(body,entrant)
            ||dev.tensura.aci.ScopedFlameJails.marked(body)&&!dev.tensura.aci.ScopedFlameJailBodyRules.physicalTarget(body,entrant))ci.cancel();
    }
}
