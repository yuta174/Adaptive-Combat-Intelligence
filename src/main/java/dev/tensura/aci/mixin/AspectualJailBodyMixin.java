package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedAspectualJails;
import io.github.manasmods.tensura.entity.magic.barrier.AirJailEntity;
import io.github.manasmods.tensura.entity.magic.barrier.WaterJailEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value={AirJailEntity.class,WaterJailEntity.class},remap=false)
abstract class AspectualJailBodyMixin implements ScopedAspectualJails.BodyHook {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$retireBeforeNativeTick(CallbackInfo ci){
        Entity body=(Entity)(Object)this;
        if(ScopedAspectualJails.marked(body)&&ScopedAspectualJails.retireIfInvalid(body))ci.cancel();
    }
    @Inject(method="canHitEntity",at=@At("RETURN"),cancellable=true,require=1)
    private void aci$originalNativeCandidate(Entity e,CallbackInfoReturnable<Boolean> cir){
        Entity body=(Entity)(Object)this;
        if(ScopedAspectualJails.marked(body)&&!ScopedAspectualJails.allow(body,e))cir.setReturnValue(false);
    }
    @Inject(method="lambda$tick$0",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$neverScopedTerrainWrite(BlockPos where,CallbackInfo ci){
        if(ScopedAspectualJails.marked((Entity)(Object)this))ci.cancel();
    }
}
