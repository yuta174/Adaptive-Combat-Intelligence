package dev.tensura.aci.mixin;
import io.github.manasmods.tensura.ability.skill.intrinsic.DrainSkill;
import io.github.manasmods.tensura.config.ability.skill.IntrinsicSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
@Mixin(value=DrainSkill.class,remap=false) public interface DrainConfigAccessor {
    @Accessor("CONFIG") static IntrinsicSkillConfig.Drain aci$config(){throw new AssertionError();}
}
