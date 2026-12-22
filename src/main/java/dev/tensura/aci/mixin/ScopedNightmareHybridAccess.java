package dev.tensura.aci.mixin;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.dualdragon.HybridDragon",remap=false)
public interface ScopedNightmareHybridAccess {
    @Accessor("ACTIVE") static Map<UUID,Object> aci$active(){throw new IllegalStateException("Native Hybrid Active accessor unavailable");}
    @Accessor("METEORS") static List<?> aci$meteors(){throw new IllegalStateException("Native Hybrid Meteors accessor unavailable");}
}
