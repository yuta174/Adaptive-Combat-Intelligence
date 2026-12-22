package dev.tensura.aci.mixin;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
public interface ScopedGravitySingularityQueues {
    @Accessor("SHOTS") static List<?> aci$shots(){throw new IllegalStateException("Native Shot queue unavailable");}
    @Accessor("SPLITS") static List<?> aci$splits(){throw new IllegalStateException("Native split queue unavailable");}
}
