package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=GrimoireBursts.FIRE_DRAGON+"FireDragonMagic",remap=false)
public interface ScopedElementalDragonFireState {
    @Accessor("BALLS") static List<?> aci$balls(){throw new AssertionError();}
    @Accessor("BREATHS") static List<?> aci$breaths(){throw new AssertionError();}
}
