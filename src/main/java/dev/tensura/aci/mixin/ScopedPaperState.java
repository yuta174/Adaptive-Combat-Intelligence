package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedPaper;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedPaper.ART,remap=false)
public interface ScopedPaperState {
    @Accessor("SHURIKEN") static List<?> aci$shots(){throw new AssertionError();}
    @Accessor("BUTTERFLIES") static List<?> aci$seekers(){throw new AssertionError();}
    @Accessor("SEAS") static List<?> aci$fields(){throw new AssertionError();}
}
