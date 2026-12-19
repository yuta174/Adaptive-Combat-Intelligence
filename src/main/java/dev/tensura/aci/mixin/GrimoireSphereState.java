package dev.tensura.aci.mixin;
import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Accessor;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSpheres",remap=false)
public interface GrimoireSphereState {
    @Accessor("SPHERES")
    static Map<UUID,Object> aci$spheres(){throw new AssertionError();}
    @Accessor("clock")
    static long aci$clock(){throw new AssertionError();}
}
