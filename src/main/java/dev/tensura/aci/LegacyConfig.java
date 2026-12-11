package dev.tensura.aci;

import java.util.EnumSet;
import java.util.Properties;

/** File-policy parsing independent of game classes. */
final class LegacyConfig {
    enum Lane {
        PROJECTILE("experimentalProjectiles"), STRENGTH("experimentalStrengthPress"),
        BATTLEWILL("experimentalHeavySlash"), FLAME("experimentalFlameBreath"),
        COAT("experimentalFortunaCoat"), UNIQUE_HEAL("experimentalUniqueSkills"),
        ULTIMATE_HEAL("experimentalUltimateSkills");

        final String key;
        Lane(String key) { this.key=key; }
    }

    private static EnumSet<Lane> narrowed = EnumSet.noneOf(Lane.class);

    static void load(Properties input) {
        var selected = EnumSet.noneOf(Lane.class);
        // A supplied global key (including explicit false) takes precedence.
        if (!input.containsKey("legacyNativeAdapters")) for (var lane : Lane.values()) {
            if (Boolean.parseBoolean(input.getProperty(lane.key))) selected.add(lane);
        }
        narrowed = selected;
    }

    static void clear() { narrowed=EnumSet.noneOf(Lane.class); }
    static boolean explicitlyMigrated(Lane lane) { return narrowed.contains(lane); }
    static boolean any() { return !narrowed.isEmpty(); }
    static boolean enables(Lane lane) { return Settings.legacyNativeAdapters || explicitlyMigrated(lane); }
    static int migratedCount() { return narrowed.size(); }

    private LegacyConfig() {}
}
