package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedHachimanAura;
import java.util.*;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedHachimanAura.PKG+"HachimanCore",remap=false)
public interface ScopedHachimanAuraState {
    @Accessor("USES") static Map<UUID,?> uses(){throw new AssertionError();}
    @Accessor("BANKS") static Map<UUID,?> banks(){throw new AssertionError();}
    @Accessor("RELEASES") static List<?> releases(){throw new AssertionError();}
}
