package dev.tensura.aci.mixin;

import dev.tensura.aci.ScopedHeroHakiInput;
import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value=ManasSkillInstance.class,remap=false)
interface ScopedHeroHakiManasCooldownAccessor extends ScopedHeroHakiInput.BoundInstance {
    @Override @Accessor("cooldownList")
    List<Integer> aci$heroCooldowns();
}
