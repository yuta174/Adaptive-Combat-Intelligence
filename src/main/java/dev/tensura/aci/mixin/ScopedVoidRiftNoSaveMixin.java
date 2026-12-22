package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedVoidRoutes;
import dev.tensura.aci.ScopedEscapeAnchor;
import dev.tensura.aci.ScopedNativeAuraVolleys;
import dev.tensura.aci.ScopedMagmaSurge;
import dev.tensura.aci.ScopedMudHands;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(value=Entity.class,remap=false)
abstract class ScopedVoidRiftNoSaveMixin {
    @Inject(method="shouldBeSaved",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$doNotPersistRift(CallbackInfoReturnable<Boolean> cb){
        if(ScopedVoidRoutes.noSave((Entity)(Object)this)||ScopedEscapeAnchor.noSave((Entity)(Object)this)||ScopedNativeAuraVolleys.marked((Entity)(Object)this)||ScopedMagmaSurge.marked((Entity)(Object)this)||ScopedMudHands.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeMegiddo.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeSevererBlade.marked((Entity)(Object)this)||dev.tensura.aci.ScopedExplosionField.marked((Entity)(Object)this))cb.setReturnValue(false);
    }
    @Inject(method="saveAsPassenger",at=@At("HEAD"),cancellable=true,require=1)
    private void aci$alsoNoPassengerSave(CompoundTag n,CallbackInfoReturnable<Boolean> cb){
        if(ScopedVoidRoutes.noSave((Entity)(Object)this)||ScopedEscapeAnchor.noSave((Entity)(Object)this)||ScopedNativeAuraVolleys.marked((Entity)(Object)this)||ScopedMagmaSurge.marked((Entity)(Object)this)||ScopedMudHands.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeMegiddo.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeSevererBlade.marked((Entity)(Object)this)||dev.tensura.aci.ScopedExplosionField.marked((Entity)(Object)this))cb.setReturnValue(false);
    }
}
