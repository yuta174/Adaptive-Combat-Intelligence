package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedMerlinPress;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedMerlinPress.P+"MerlinMagicHelper",remap=false)
public interface ScopedMerlinQueue {
    @Accessor("STORMS") static List<?> aci$storms(){throw new AssertionError();}
    @Accessor("BALLS") static List<?> aci$balls(){throw new AssertionError();}
}
