package dev.tensura.aci.mixin;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerForms",remap=false)
public interface ScopedArcaneBeamQueue {
    @Accessor("BEAMS") static List<Object> aci$beams(){throw new AssertionError();}
    @Accessor("CONES") static List<Object> aci$cones(){throw new AssertionError();}
}
