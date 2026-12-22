package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedGoldDevil;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedGoldDevil.PKG+"SlayerArts",remap=false)
public interface ScopedGoldDevilChargeAccess {
    @Accessor("CHARGING") static Map<UUID,?> aci$arcaneCharges(){throw new AssertionError();}
}
