package dev.tensura.aci;

import java.util.Locale;

final class DecisionBudget {
    private static final int HISTORY = 200;

    private static final class Sample {
        long tick = Long.MIN_VALUE;
        int decisions, deferred, holds;
        long decisionNanos, holdNanos;

        void reset(long now) {
            tick = now;
            decisions = deferred = holds = 0;
            decisionNanos = holdNanos = 0;
        }
    }

    record Snapshot(int ticks, int decisions, int peakDecisions, int deferred, int holds,
                    long decisionNanos, long holdNanos, long peakNanos) {
        String report() {
            double scale = Math.max(1, ticks) * 1_000_000.0;
            return String.format(Locale.ROOT,
                "ACI last %d completed ticks | %d decisions (%d peak/tick), %d deferred, %d held steps | %.3f decision and %.3f held ms/tick, %.3f combined peak",
                ticks, decisions, peakDecisions, deferred, holds,
                decisionNanos / scale, holdNanos / scale, peakNanos / 1_000_000.0);
        }
    }

    private final Sample[] history = new Sample[HISTORY + 1];
    private final long firstTick;

    DecisionBudget(long firstTick) {
        this.firstTick = firstTick;
        for (int i = 0; i < history.length; i++) history[i] = new Sample();
    }

    private Sample at(long tick) {
        Sample sample = history[Math.floorMod(tick, history.length)];
        if (sample.tick != tick) sample.reset(tick);
        return sample;
    }

    boolean take(long tick, int limit, int micros) {
        Sample sample = at(tick);
        if (sample.decisions >= limit || (micros > 0 && sample.decisionNanos >= micros * 1000L)) {
            sample.deferred++;
            return false;
        }
        sample.decisions++;
        return true;
    }

    void recordDecision(long tick, long nanos) { at(tick).decisionNanos += nanos; }

    void recordHold(long tick, long nanos) {
        Sample sample = at(tick);
        sample.holds++;
        sample.holdNanos += nanos;
    }

    Snapshot snapshot(long now) {
        int ticks = (int)Math.min(HISTORY, Math.max(0, now - firstTick));
        int decisions = 0, peakDecisions = 0, deferred = 0, holds = 0;
        long decisionNanos = 0, holdNanos = 0, peakNanos = 0;
        for (Sample sample : history) {
            if (sample.tick < now - ticks || sample.tick >= now) continue;
            decisions += sample.decisions;
            peakDecisions = Math.max(peakDecisions, sample.decisions);
            deferred += sample.deferred;
            holds += sample.holds;
            decisionNanos += sample.decisionNanos;
            holdNanos += sample.holdNanos;
            peakNanos = Math.max(peakNanos, sample.decisionNanos + sample.holdNanos);
        }
        return new Snapshot(ticks, decisions, peakDecisions, deferred, holds, decisionNanos, holdNanos, peakNanos);
    }
}
