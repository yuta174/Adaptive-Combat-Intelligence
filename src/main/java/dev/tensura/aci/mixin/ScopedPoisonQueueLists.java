package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedPoisonSweeps;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=ScopedPoisonSweeps.POISON,remap=false)
public interface ScopedPoisonQueueLists {
    @Accessor("ROARS") static List<?> aci$roars(){throw new AssertionError();}
    @Accessor("WINGS") static List<?> aci$wings(){throw new AssertionError();}
    @Accessor("FANGS") static List<?> aci$fangs(){throw new AssertionError();}
    @Accessor("STORMS") static List<?> aci$storms(){throw new AssertionError();}
    @Accessor("VENOMS") static Map<UUID,?> aci$venoms(){throw new AssertionError();}
}
