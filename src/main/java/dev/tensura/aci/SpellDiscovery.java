package dev.tensura.aci;

import java.util.HashSet;
import java.util.Set;

/** Session-only bounded exploration. The ordinary ACI planner still decides whether this is the best cast. */
final class SpellDiscovery {
    static final double BONUS = 15;
    private static final int LIMIT = 16;
    private static final long INTERVAL = 160;

    private Set<String> attempted;
    private long nextTick;

    boolean available(String key, long tick) {
        return tick >= nextTick && (attempted == null || (attempted.size() < LIMIT && !attempted.contains(key)));
    }

    void attempt(String key, long tick) {
        if (!available(key,tick)) return;
        if (attempted == null) attempted = new HashSet<>();
        attempted.add(key);
        nextTick = tick + INTERVAL;
    }
}
