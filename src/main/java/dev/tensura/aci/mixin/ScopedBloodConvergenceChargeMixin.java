package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedBloodTechniques;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.blood.BloodTechnique$Charges",remap=false)
abstract class ScopedBloodConvergenceChargeMixin implements ScopedBloodTechniques.ChargeRecord {
    @Override @Accessor("count") public abstract int aci$chargeCount();
    @Override @Accessor("expires") public abstract long aci$chargeExpiry();
}
