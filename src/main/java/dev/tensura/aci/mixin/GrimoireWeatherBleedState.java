package dev.tensura.aci.mixin;

import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireSeekers",remap=false)
public interface GrimoireWeatherBleedState {
    @Accessor("BLEEDS") static Map<UUID,Object> aci$bleeds(){throw new AssertionError();}
}
