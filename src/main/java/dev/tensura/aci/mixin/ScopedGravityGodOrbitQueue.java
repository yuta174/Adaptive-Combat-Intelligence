package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedGravityGodOrbit;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedGravityGodOrbit.PKG+"SlayerForms",remap=false)
public interface ScopedGravityGodOrbitQueue {
    @Accessor("ORBITS") static Map<?,?> aci$orbits(){throw new IllegalStateException("Native Orbit map unavailable");}
}
