package dev.tensura.aci.mixin;

import io.github.manasmods.tensura.ability.skill.common.VoiceCannonSkill;
import io.github.manasmods.tensura.config.ability.skill.CommonSkillConfig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=VoiceCannonSkill.class,remap=false)
public interface VoiceCannonConfigAccessor {
    @Accessor("CONFIG")
    static CommonSkillConfig.VoiceCannon aci$config() { throw new AssertionError(); }
}
