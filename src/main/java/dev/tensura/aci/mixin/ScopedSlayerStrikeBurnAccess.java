package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedSlayerFireBrand;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=ScopedSlayerFireBrand.PREFIX+"SlayerArts",remap=false)
public interface ScopedSlayerStrikeBurnAccess {
    @Accessor("BURNS") static Map<?,?> aci$burns(){throw new IllegalStateException("Pinned SlayerArts BURNS unavailable");}
}
