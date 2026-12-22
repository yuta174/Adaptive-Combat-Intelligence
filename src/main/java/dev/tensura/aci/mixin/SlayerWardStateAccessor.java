package dev.tensura.aci.mixin;

import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerWards",remap=false)
public interface SlayerWardStateAccessor {
    @Accessor("BRANDS") static Map<?,?> aci$brands(){throw new IllegalStateException("Native brands accessor unavailable");}
    @Accessor("CONDUCTORS") static Map<?,?> aci$conductors(){throw new IllegalStateException("Native conductors accessor unavailable");}
}
