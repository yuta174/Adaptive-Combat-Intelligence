package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import io.github.manasmods.tensura.ability.skill.resist.ResistSkill;
import java.util.List;

/** Describes adapters, not cast permission; native requirements and config still apply. */
final class AbilityCoverage {
    record Row(int declaredModes, List<Integer> nativeModes, String category) {
        String describe() {
            return category + " (" + nativeModes + " of " + declaredModes + " declared modes)";
        }
    }

    static Row of(ManasSkillInstance skill) {
        int declared = Math.max(0, skill.getModes());
        var modes = AciApi.supportedModes(skill).stream().filter(mode -> mode >= 0 && mode < declared).sorted().toList();
        String category = !modes.isEmpty() ? modes.size() == declared ? "adapter" : "partial adapter"
            : AciApi.supportsToggle(skill) ? "toggle adapter"
            : AciApi.supportsTouch(skill) ? "touch adapter"
            : skill.getSkill() instanceof ResistSkill ? "native resistance"
            : "no ACI adapter";
        return new Row(declared, modes, category);
    }
}
