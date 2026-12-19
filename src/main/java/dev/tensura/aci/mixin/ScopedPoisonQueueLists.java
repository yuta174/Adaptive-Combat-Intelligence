package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedPoisonSweeps;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedPoisonSweeps.POISON,remap=false)
public interface ScopedPoisonQueueLists {
    @Accessor("ROARS") static List<?> aci$roars(){throw new AssertionError();}
    @Accessor("WINGS") static List<?> aci$wings(){throw new AssertionError();}
}
