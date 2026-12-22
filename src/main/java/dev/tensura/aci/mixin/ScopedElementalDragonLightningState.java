package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets=GrimoireBursts.LIGHTNING_DRAGON+"LightningDragonMagic",remap=false)
public interface ScopedElementalDragonLightningState {
    @Accessor("BODIES") static List<?> aci$bodies(){throw new AssertionError();}
    @Accessor("SPEARS") static List<?> aci$spears(){throw new AssertionError();}
    @Accessor("DOMES") static List<?> aci$domes(){throw new AssertionError();}
}
