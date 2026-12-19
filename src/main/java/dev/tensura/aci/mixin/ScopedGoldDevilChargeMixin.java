package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.*;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.*;
@Pseudo @Mixin(targets=ScopedGoldDevil.PKG+"SlayerArts",remap=false)
abstract class ScopedGoldDevilChargeMixin {
    @WrapMethod(method="charge")
    private static void aci$captureCharge(LivingEntity a,long bit,Operation<Void> stock){
        ScopedGoldDevilCharge.nativeCharge(a,bit,()->stock.call(a,bit));
    }
    @WrapMethod(method="stopCharge")
    private static void aci$onlyOwnedStop(LivingEntity a,Operation<Void> stock){
        ScopedGoldDevilCharge.nativeStop(a,()->stock.call(a));
    }
}
