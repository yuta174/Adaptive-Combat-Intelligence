package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedCoreFlight;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Entity.class,remap=false)
abstract class ScopedCoreFlightForeignMixin {
    @Inject(method="setNoGravity",at=@At("HEAD"),require=1)
    private void aci$yield(boolean value,CallbackInfo ci){ScopedCoreFlight.foreign((Entity)(Object)this);}
}
