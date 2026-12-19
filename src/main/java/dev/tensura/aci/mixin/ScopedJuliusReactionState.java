package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedTimeReactions;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedTimeReactions.JULIUS,remap=false)
public interface ScopedJuliusReactionState {
    @Accessor("GLIMPSES") static Map<?,?> aci$glimpses(){throw new AssertionError();}
}
