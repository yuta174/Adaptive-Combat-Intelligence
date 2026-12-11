package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.extra.SnakeEyeSkill;
import io.github.manasmods.tensura.config.ability.skill.ExtraSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=SnakeEyeSkill.class,remap=false)
public interface SnakeEyeConfigAccessor {
    @Accessor("CONFIG") static ExtraSkillConfig.SnakeEye aci$snakeConfig(){throw new AssertionError();}
}
