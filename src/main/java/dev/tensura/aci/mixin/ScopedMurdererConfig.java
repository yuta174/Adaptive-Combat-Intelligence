package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedMurderer;
import io.github.manasmods.tensura.config.ability.skill.UniqueSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets=ScopedMurderer.TYPE,remap=false)
public interface ScopedMurdererConfig {
    @Accessor("CONFIG")
    static UniqueSkillConfig.Murderer aci$config(){throw new AssertionError();}
}
