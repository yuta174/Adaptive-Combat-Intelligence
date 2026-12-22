package dev.tensura.aci.mixin;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import dev.tensura.aci.ScopedLumin;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.entity.lumin.LuminProjectile",remap=false)
public abstract class ScopedLuminSpearFlightMixin {
    @WrapMethod(method="tick")
    private void aci$originalFlight(Operation<Void> stock){
        dev.tensura.aci.ScopedNightmareBodies.tick((Entity)(Object)this,()->ScopedLumin.spearTick((Entity)(Object)this,()->stock.call()));
    }
}
