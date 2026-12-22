package dev.tensura.aci.mixin;
import dev.tensura.aci.GrimoireBursts;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=GrimoireBursts.SHADOW_DRAGON+"ShadowDragonMagic",remap=false)
public interface ScopedShadowDragonCrashQueue {
    @Accessor("CRASHES") static List<?> aci$crashes(){throw new AssertionError();}
}
