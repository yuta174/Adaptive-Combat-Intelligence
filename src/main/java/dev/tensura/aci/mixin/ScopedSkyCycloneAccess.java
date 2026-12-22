package dev.tensura.aci.mixin;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerTornadoes",remap=false)
public interface ScopedSkyCycloneAccess {
    @Accessor("TWISTERS") static List<Object> aci$twisters(){throw new AssertionError();}
}
