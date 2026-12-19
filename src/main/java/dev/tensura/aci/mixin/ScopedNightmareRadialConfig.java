package dev.tensura.aci.mixin;
import com.github.hvnbael.trnightmare.config.ability.battlewill.NightmareBattlewillArtsConfig;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.gen.Invoker;
@Pseudo @Mixin(targets="com.github.hvnbael.trnightmare.ability.battlewill.ArtSupport",remap=false)
public interface ScopedNightmareRadialConfig {
    @Invoker("cfg") static NightmareBattlewillArtsConfig aci$config(){throw new AssertionError();}
}