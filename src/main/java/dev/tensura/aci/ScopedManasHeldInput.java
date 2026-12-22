package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.SkillAPI;
import net.minecraft.world.entity.LivingEntity;

/** Preset occupancy belongs to Tensura; in-progress button holds belong to Manas. */
final class ScopedManasHeldInput {
    private ScopedManasHeldInput() {}
    static boolean idle(LivingEntity actor) {
        var skills = SkillAPI.getSkillsFrom(actor);
        return skills != null && skills.getHeldSkills().isEmpty();
    }
}
