package dev.tensura.aci.mixin;
import dev.tensura.aci.GnomeEarthJail;
import io.github.manasmods.tensura.entity.monster.WarGnomeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(value=WarGnomeEntity.class,remap=false)
abstract class WarGnomeEarthJailStockMixin {
    // The stock gravity sphere is still ticking after its owner clears MagicID.
    @Inject(method="gravitySphere()V",at=@At("HEAD"))
    private void aci$observeStockSphere(CallbackInfo ci){
        GnomeEarthJail.stockSphere((WarGnomeEntity)(Object)this);
    }
}
