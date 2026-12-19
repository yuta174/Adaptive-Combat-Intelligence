package dev.tensura.aci.mixin;

import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.DevilSlayerArts",remap=false)
public interface ScopedDevilZerothQueues {
    @Accessor("ARROWS") static List<?> aci$arrows(){throw new IllegalStateException("Native arrow queue unavailable");}
    @Accessor("BURSTS") static List<?> aci$bursts(){throw new IllegalStateException("Native burst queue unavailable");}
}
