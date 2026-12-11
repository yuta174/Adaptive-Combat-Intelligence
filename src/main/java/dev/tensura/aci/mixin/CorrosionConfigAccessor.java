package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.common.CorrosionSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=CorrosionSkill.class,remap=false)
public interface CorrosionConfigAccessor {
    @Accessor("CONFIG")
    static CommonSkillConfig.Corrosion aci$config(){throw new AssertionError();}
}
