package dev.tensura.aci.mixin;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.DragonSlayerKit",remap=false)
public interface ScopedElementalDragonKitState {
    @Accessor("CHARGING") static Map<UUID,?> aci$charges(){throw new AssertionError();}
}
