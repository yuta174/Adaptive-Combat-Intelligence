package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.common.StrengthSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=StrengthSkill.class,remap=false)
public interface StrengthConfigAccessor {
    @Accessor("CONFIG")
    static CommonSkillConfig.Strength aci$config(){throw new AssertionError();}
}
