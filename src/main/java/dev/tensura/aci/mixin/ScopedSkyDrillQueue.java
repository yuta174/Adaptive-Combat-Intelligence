package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedSkyDrill;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedSkyDrill.PKG+"SkyDragonMagic",remap=false)
public interface ScopedSkyDrillQueue {
    @Accessor("DRILLS") static List<?> aci$drills(){throw new AssertionError();}
}
