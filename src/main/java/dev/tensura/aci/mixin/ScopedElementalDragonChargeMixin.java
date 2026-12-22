package dev.tensura.aci.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.GrimoireBursts;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit",remap=false)
public abstract class ScopedElementalDragonChargeMixin {
    @WrapMethod(method="charge")
    private static void aci$chargedField(LivingEntity a,int bit,Operation<Void> stock){
        GrimoireBursts.chargeUpdate(a,bit,()->stock.call(a,bit));
    }
    @WrapMethod(method="stopCharge")
    private static void aci$releasedField(LivingEntity a,Operation<Void> stock){
        GrimoireBursts.chargeStop(a,()->stock.call(a));
    }
}
