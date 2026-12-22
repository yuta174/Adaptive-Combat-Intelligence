package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedTimeAccelerate;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedTimeAccelerate.TIME,remap=false)
public interface ScopedTimeAccelerateAccess {
    @Accessor("ACCELS") static Map<UUID,?> aci$records(){throw new AssertionError();}
}
