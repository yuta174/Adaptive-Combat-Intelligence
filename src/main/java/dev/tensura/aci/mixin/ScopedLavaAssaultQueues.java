package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedLavaAssault;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedLavaAssault.L+"LavaMagic",remap=false)
public interface ScopedLavaAssaultQueues {
    @Accessor("ERUPTIONS") static List<?> aci$eruptions(){throw new AssertionError();}
    @Accessor("FISTS") static List<?> aci$fists(){throw new AssertionError();}
    @Accessor("VOLCANOES") static List<?> aci$volcanoes(){throw new AssertionError();}
}
