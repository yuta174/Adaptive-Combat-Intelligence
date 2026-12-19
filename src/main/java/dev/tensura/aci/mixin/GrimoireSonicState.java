package dev.tensura.aci.mixin;

import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.Grimoire",remap=false)
public interface GrimoireSonicState {
    @Accessor("RESONANT") static Map<UUID,Object> aci$resonant(){throw new AssertionError();}
    @Accessor("NOTES") static Map<UUID,Object> aci$notes(){throw new AssertionError();}
}
