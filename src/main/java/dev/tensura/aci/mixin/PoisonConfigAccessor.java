package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.common.PoisonSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=PoisonSkill.class,remap=false)
public interface PoisonConfigAccessor {
    @Accessor("CONFIG")
    static CommonSkillConfig.Poison aci$config(){throw new AssertionError();}
}
