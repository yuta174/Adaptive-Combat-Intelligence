package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.magic.aspectual.earth.StoneShotMagic;
import io.github.manasmods.tensura.config.ability.magic.AspectualMagicConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = StoneShotMagic.class, remap = false)
public interface StoneShotConfigAccessor {
    @Accessor("CONFIG")
    static AspectualMagicConfig.StoneShot aci$config() { throw new AssertionError(); }
}
