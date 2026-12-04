package dev.tensura.aci;
import net.minecraft.world.entity.Mob;
import java.util.UUID;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
/** Fixed-size, collision-safe slots. No global database, unbounded lists, or player-sourced data. */
final class CombatMemory {
    private static final String ROOT="tensura_aci_memory_v1_";
    static final int SLOTS=64;
    private static final int PROBES=4;
    static String key(UUID opponent,String ability){return opponent+"|"+ability;}
    static int slot(String key){return Math.floorMod(key.hashCode(),SLOTS);}
    static double unpack(int value){return Math.clamp(value/10.0,-36,20);}
    static int pack(double value){return Double.isFinite(value)?(int)Math.round(Math.clamp(value,-36,20)*10):0;}
    static double read(Mob mob, UUID opponent, String ability) {
        if (!Settings.persistentMemory || opponent == null) return 0;
        String key = key(opponent, ability);
        int home = slot(key);
        var tag = mob.getPersistentData();
        for (int offset = 0; offset < PROBES; offset++) {
            String prefix = ROOT + ((home + offset) % SLOTS);
            if (key.equals(tag.getString(prefix + "_key"))) return unpack(tag.getInt(prefix + "_score"));
        }
        return 0;
    }

    static void write(Mob mob, UUID opponent, String ability, double value) {
        if (!Settings.persistentMemory || opponent == null || ability.length() > 200) return;
        String key = key(opponent, ability);
        int home = slot(key);
        var tag = mob.getPersistentData();
        String chosen = null;
        for (int offset = 0; offset < PROBES; offset++) {
            String prefix = ROOT + ((home + offset) % SLOTS);
            String existing = tag.getString(prefix + "_key");
            if (key.equals(existing)) {
                chosen = prefix;
                break;
            }
            if (existing.isEmpty() && chosen == null) chosen = prefix;
        }
        if (chosen == null) chosen = ROOT + home;
        tag.putString(chosen + "_key", key);
        tag.putInt(chosen + "_score", pack(value));
    }

    /** Delayed impacts may update durable history, but never another opponent's active scores. */
    static boolean record(Mob mob, UUID activeOpponent, Map<String, Double> encounter,
                          UUID observedOpponent, String key, boolean effective, Policy.Profile profile) {
        if (observedOpponent == null) return false;
        boolean active = Objects.equals(activeOpponent, observedOpponent);
        if (!active && !Settings.persistentMemory) return false;
        Double current = active ? encounter.get(key) : null;
        double previous = current != null ? current : read(mob, observedOpponent, key);
        double score = Policy.update(previous, effective, profile);
        if (active && (encounter.size() < SLOTS || current != null)) encounter.put(key, score);
        write(mob, observedOpponent, key, score);
        return true;
    }

    static Map<String, Double> saved(Mob mob) {
        var observations = new LinkedHashMap<String, Double>();
        var tag = mob.getPersistentData();
        for (int index = 0; index < SLOTS; index++) {
            String prefix = ROOT + index;
            String key = tag.getString(prefix + "_key");
            if (!key.isEmpty()) observations.put(key, unpack(tag.getInt(prefix + "_score")));
        }
        return observations;
    }

    static void clear(Mob mob) {
        var tag = mob.getPersistentData();
        for (int index = 0; index < SLOTS; index++) {
            String prefix = ROOT + index;
            tag.remove(prefix + "_key");
            tag.remove(prefix + "_score");
        }
    }

    private CombatMemory(){}
}
