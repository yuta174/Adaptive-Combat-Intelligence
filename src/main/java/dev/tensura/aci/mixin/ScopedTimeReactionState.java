package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimeReactions;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedTimeReactions.TIME,remap=false)
public interface ScopedTimeReactionState {
    @Accessor("ECHOERS") static Map<?,?> aci$echoers(){throw new AssertionError();}
}
