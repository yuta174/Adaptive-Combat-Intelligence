package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedAnnihilationBloom;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedAnnihilationBloom.TYPE,remap=false)
public interface ScopedAnnihilationBloomAccess {
    @Accessor("CLOUDS") static Map<UUID,?> clouds(){throw new AssertionError();}
}
