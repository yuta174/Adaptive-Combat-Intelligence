package dev.tensura.aci.mixin;

import com.github.hvnbael.trnightmare.config.ability.magic.NightmareSteelMagicConfig.SteelThornField;
import dev.tensura.aci.NightmaresQueuedFields;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets=NightmaresQueuedFields.SPELL,remap=false)
public interface NightmaresSteelConfig {
    @Invoker("cfg")
    static SteelThornField aci$config(){throw new AssertionError();}
}
