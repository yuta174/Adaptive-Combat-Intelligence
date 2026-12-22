package dev.tensura.aci.mixin;
import dev.tensura.aci.GnomeStorm;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(Entity.class)
abstract class GnomeStormSaveMixin{
 @Inject(method="shouldBeSaved",at=@At("HEAD"),cancellable=true)
 private void aci$rejectStormSave(CallbackInfoReturnable<Boolean> c){if(dev.tensura.aci.ScopedChainExplosion.marked((Entity)(Object)this)||dev.tensura.aci.ScopedPrismaticFracture.marked((Entity)(Object)this)||dev.tensura.aci.ScopedEarthConstructs.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeSummons.marked((Entity)(Object)this)||dev.tensura.aci.DemonChannels.gokMarked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeLightVolley.marked((Entity)(Object)this)||dev.tensura.aci.ShizuHeatStorm.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreBeams.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreClouds.marked((Entity)(Object)this)||GnomeStorm.marked((Entity)(Object)this)||dev.tensura.aci.ProjectileSpells.cutShot((Entity)(Object)this)||dev.tensura.aci.DemonChannels.greyMarked((Entity)(Object)this))c.setReturnValue(false);}
 @Inject(method="saveAsPassenger",at=@At("HEAD"),cancellable=true)
 private void aci$rejectStormPassengerSave(CompoundTag tag,CallbackInfoReturnable<Boolean> c){if(dev.tensura.aci.ScopedChainExplosion.marked((Entity)(Object)this)||dev.tensura.aci.ScopedPrismaticFracture.marked((Entity)(Object)this)||dev.tensura.aci.ScopedEarthConstructs.marked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeSummons.marked((Entity)(Object)this)||dev.tensura.aci.DemonChannels.gokMarked((Entity)(Object)this)||dev.tensura.aci.ScopedNativeLightVolley.marked((Entity)(Object)this)||dev.tensura.aci.ShizuHeatStorm.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreBeams.marked((Entity)(Object)this)||dev.tensura.aci.ScopedCoreClouds.marked((Entity)(Object)this)||GnomeStorm.marked((Entity)(Object)this)||dev.tensura.aci.ProjectileSpells.cutShot((Entity)(Object)this)||dev.tensura.aci.DemonChannels.greyMarked((Entity)(Object)this))c.setReturnValue(false);}
}
