package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.*;
import dev.tensura.aci.*;
import io.github.manasmods.tensura.entity.magic.barrier.FireJailEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;

@Mixin(value=FireJailEntity.class,remap=false)
abstract class ScopedFireJailBodyMixin implements ScopedFlameJails.BodyHook {
    @Inject(method="tick",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$scopedFireJailValidity(CallbackInfo ci) {
        var body=(FireJailEntity)(Object)this;
        if(ScopedFlameJails.marked(body)&&ScopedFlameJails.retireIfInvalid(body)) ci.cancel();
    }
    @Inject(method="canHitEntity",at=@At("RETURN"),cancellable=true,require=1)
    private void aci$originalPulse(Entity e,CallbackInfoReturnable<Boolean> cir) {
        var b=(FireJailEntity)(Object)this;
        if(ScopedFlameJails.marked(b)&&(!(e instanceof LivingEntity t)||!ScopedFlameJailBodyRules.pulse(b,t)))
            cir.setReturnValue(false);
    }
    @WrapOperation(method="tick",at=@At(value="INVOKE",
        target="Lio/github/manasmods/tensura/entity/magic/barrier/FireJailEntity;shouldGrief()Z"),require=1)
    private boolean aci$noScopedFireGrief(FireJailEntity body,Operation<Boolean> nativeGrief) {
        return !ScopedFlameJails.marked(body)&&nativeGrief.call(body);
    }
    @Inject(method="lambda$tick$0",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$neverMeltPowderSnow(BlockPos where,CallbackInfo ci) {
        if(ScopedFlameJails.marked((Entity)(Object)this)) ci.cancel();
    }
}
