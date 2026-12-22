package dev.tensura.aci.mixin;

import java.util.Map;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;

@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.magic.grimoire.GrimoireRains",remap=false)
public interface GrimoireWeatherRainState {
    @Accessor("RAINS") static Map<UUID,Object> aci$rains(){throw new AssertionError();}
}
