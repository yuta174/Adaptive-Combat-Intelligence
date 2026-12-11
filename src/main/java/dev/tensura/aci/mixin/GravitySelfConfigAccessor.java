package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.common.GravityFieldSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=GravityFieldSkill.class,remap=false)
public interface GravitySelfConfigAccessor {
    @Accessor("CONFIG")
    static CommonSkillConfig.GravityField aci$config(){throw new AssertionError();}
}
