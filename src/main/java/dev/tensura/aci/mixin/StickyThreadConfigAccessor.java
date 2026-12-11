package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.extra.StickySteelThreadSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=StickySteelThreadSkill.class,remap=false)
public interface StickyThreadConfigAccessor {
    @Accessor("CONFIG") static ExtraSkillConfig.StickySteelThread aci$stickyConfig(){throw new AssertionError();}
}
