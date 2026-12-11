package dev.tensura.aci;

import io.github.manasmods.manascore.skill.api.ManasSkillInstance;
import dev.tensura.aci.LegacyConfig.Lane;

/** Older explicit feature switches migrate to only the native families they name. */
final class LegacyLanes {
    static boolean couldMatch(ManasSkillInstance skill) {
        if (Settings.legacyNativeAdapters) return true;
        if (!LegacyConfig.any() || skill.getSkillId()==null) return false;
        return (LegacyConfig.explicitlyMigrated(Lane.PROJECTILE) && ProjectileSpells.migrationCandidate(skill))
            || switch (skill.getSkillId().toString()) {
                case "tensura:strength" -> LegacyConfig.explicitlyMigrated(Lane.STRENGTH);
                case "tensura:heavy_slash" -> LegacyConfig.explicitlyMigrated(Lane.BATTLEWILL);
                case "tensura:flame_breath" -> LegacyConfig.explicitlyMigrated(Lane.FLAME);
                case "foxablazeultimate:fortuna" -> LegacyConfig.explicitlyMigrated(Lane.COAT);
                case "tensura:healer" -> LegacyConfig.explicitlyMigrated(Lane.UNIQUE_HEAL);
                case "trnightmare:asmodeus" -> LegacyConfig.explicitlyMigrated(Lane.ULTIMATE_HEAL);
                default -> false;
            };
    }

    static boolean allows(ManasSkillInstance skill, AciApi.Adapter adapter) {
        if (Settings.legacyNativeAdapters) return true;
        if (!couldMatch(skill)) return false;
        if (LegacyConfig.explicitlyMigrated(Lane.PROJECTILE) && adapter.projectile()
            && adapter==ProjectileSpells.adapter(skill)) return true;
        return switch (skill.getSkillId().toString()) {
            case "tensura:strength" -> LegacyConfig.explicitlyMigrated(Lane.STRENGTH) && StrengthPress.tracked(adapter);
            case "tensura:heavy_slash" -> LegacyConfig.explicitlyMigrated(Lane.BATTLEWILL) && HeavySlashPress.tracked(adapter);
            case "tensura:flame_breath" -> LegacyConfig.explicitlyMigrated(Lane.FLAME) && FlameBreathChannel.tracked(adapter);
            case "foxablazeultimate:fortuna" -> LegacyConfig.explicitlyMigrated(Lane.COAT) && NativeSelfEffectPress.tracked(adapter);
            case "tensura:healer" -> LegacyConfig.explicitlyMigrated(Lane.UNIQUE_HEAL) && adapter.mode()==0
                && AdvancedAdapters.get(skill).contains(adapter);
            case "trnightmare:asmodeus" -> LegacyConfig.explicitlyMigrated(Lane.ULTIMATE_HEAL) && adapter.mode()==3
                && UltimateAdapters.get(skill).contains(adapter);
            default -> false;
        };
    }

    private LegacyLanes() {}
}
