package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedRisingDragon;
import java.util.*;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedRisingDragon.TICKER,remap=false)
public interface ScopedRisingDragonAccess {
    @Accessor("TASKS") static List<?> aci$risingTasks(){throw new AssertionError();}
    @Accessor("JUGGLES") static Map<UUID,Map<UUID,Long>> aci$risingJuggles(){throw new AssertionError();}
}
