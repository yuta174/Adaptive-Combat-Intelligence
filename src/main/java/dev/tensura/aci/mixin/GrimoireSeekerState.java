package dev.tensura.aci.mixin;
import java.util.Map;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo
@Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers",remap=false)
public interface GrimoireSeekerState {
    @Accessor("ORBITS") static Map<?,?> aci$orbits(){throw new AssertionError();}
}
