package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.common.ParalysisSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=ParalysisSkill.class,remap=false)
public interface ParalysisConfigAccessor {
    @Accessor("CONFIG")
    static CommonSkillConfig.Paralysis aci$config(){throw new AssertionError();}
}
