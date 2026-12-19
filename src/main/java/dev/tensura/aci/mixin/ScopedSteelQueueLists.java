package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedChantedSteel;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedChantedSteel.STEEL,remap=false)
public interface ScopedSteelQueueLists {
    @Accessor("LOGS") static List<?> aci$logs(){throw new AssertionError();}
    @Accessor("ROARS") static List<?> aci$roars(){throw new AssertionError();}
    @Accessor("FIELDS") static List<?> aci$fields(){throw new AssertionError();}
    @Accessor("RAINS") static List<?> aci$rains(){throw new AssertionError();}
    @Accessor("SWINGS") static List<?> aci$swings(){throw new AssertionError();}
    @Accessor("SPIKES") static List<?> aci$spikes(){throw new AssertionError();}
}
