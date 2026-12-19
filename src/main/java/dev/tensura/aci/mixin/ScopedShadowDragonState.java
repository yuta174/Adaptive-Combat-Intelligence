package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic",remap=false)
public interface ScopedShadowDragonState {
    @Accessor("ROARS") static List<?> aci$roars(){throw new AssertionError();}
}
