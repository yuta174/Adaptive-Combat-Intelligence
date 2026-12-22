package dev.tensura.aci.mixin;
import java.util.List;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.slayer.SlayerHazards",remap=false)
public interface ScopedSlayerHazardQueue{
    @Accessor("HAZARDS") static List<?> aci$hazards(){throw new AssertionError();}
}
