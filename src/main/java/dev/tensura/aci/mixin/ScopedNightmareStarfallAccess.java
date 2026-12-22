package dev.tensura.aci.mixin;
import dev.tensura.aci.ScopedStarfallRush;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets=ScopedStarfallRush.STAR+"StellarMagic",remap=false)
public interface ScopedNightmareStarfallAccess {
    @Accessor("RUSHES") static Map<UUID,Object> aci$rushMap(){throw new AssertionError();}
    @Accessor("SAFE_FALL") static Map<UUID,Long> aci$fallMap(){throw new AssertionError();}
}
