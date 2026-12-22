package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTime;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedTime.TIME,remap=false)
public interface ScopedTimeState {
    @Accessor("AGING") static List<?> aci$aging(){throw new AssertionError();}
}
