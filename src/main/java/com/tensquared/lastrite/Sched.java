package com.tensquared.lastrite;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/** Small jobs that run on the server tick. */
public final class Sched {
    private static final List<BooleanSupplier> JOBS = new ArrayList<>();
    private static final List<BooleanSupplier> ADDED = new ArrayList<>();

    private Sched() {}

    public static void clear() { JOBS.clear(); ADDED.clear(); }

    public static void tick() {
        JOBS.addAll(ADDED);
        ADDED.clear();
        JOBS.removeIf(j -> {
            try { return j.getAsBoolean(); } catch (RuntimeException e) { LastRite.LOG.error("A timed job failed and was stopped", e); return true; }
        });
    }

    public static void later(int ticks, Runnable r) {
        int[] t = {ticks};
        ADDED.add(() -> { if (--t[0] > 0) return false; r.run(); return true; });
    }

    /** Runs step once per tick while keep is true, then end exactly once. */
    public static void repeat(int ticks, BooleanSupplier keep, IntConsumer step, Runnable end) {
        int[] t = {0};
        ADDED.add(() -> {
            if (t[0] >= ticks || !keep.getAsBoolean()) { end.run(); return true; }
            step.accept(t[0]++);
            return false;
        });
    }
}
