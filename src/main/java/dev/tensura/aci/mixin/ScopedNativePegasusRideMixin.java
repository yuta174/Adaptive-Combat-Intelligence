package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedNativeSummons;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo @Mixin(targets="io.github.manasmods.tensura.entity.template.TensuraRideableEntity",remap=false)
abstract class ScopedNativePegasusRideMixin {
    @Inject(method="canAddPassenger(Lnet/minecraft/world/entity/Entity;)Z",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$noNativeRiding(Entity rider,CallbackInfoReturnable<Boolean> cb){
        Entity self=(Entity)(Object)this;
        if(ScopedNativeSummons.marked(self))cb.setReturnValue(false);
    }
}
