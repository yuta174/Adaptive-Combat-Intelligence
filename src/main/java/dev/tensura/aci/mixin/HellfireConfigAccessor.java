package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.magic.spiritual.fire.HellfireMagic;
import io.github.manasmods.tensura.config.ability.magic.SpiritualMagicConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = HellfireMagic.class, remap = false)
public interface HellfireConfigAccessor {
    @Accessor("CONFIG")
    static SpiritualMagicConfig.Hellfire aci$config() { throw new AssertionError(); }
}
