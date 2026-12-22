package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedArkTwin;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedArkTwin.HELPER,remap=false)
public interface ScopedArkTwinMaps {
    @Accessor("MARKS") static Map<UUID,Object> forward(){throw new AssertionError();}
    @Accessor("SEALS") static Map<UUID,Object> seals(){throw new AssertionError();}
    @Accessor("MARKED_BY") static Map<UUID,UUID> reverse(){throw new AssertionError();}
}
