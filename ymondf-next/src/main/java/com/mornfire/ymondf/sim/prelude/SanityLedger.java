package com.mornfire.ymondf.sim.prelude;

import com.mornfire.ymondf.sim.progress.PlayerFlags;

public final class SanityLedger {
    public static final int MIN = 0;
    public static final int MAX = 100;

    public static final int STEP = 20;

    public static final int NIGHT_DRAIN = -1;
    public static final int DEEP_NIGHT_DRAIN = -2;
    public static final int DAY_GAIN = 2;
    public static final int LIGHT_GAIN = 3;
    public static final int PAGE_COST = 8;

    public static final double DEEP_NIGHT = 0.8D;
    public static final int WHISPER_BELOW = 30;
    public static final int BREATH_BELOW = 15;

    static final String PAGE_BASELINE = com.mornfire.ymondf.sim.progress.ProgressKeys.PAGE_BASELINE;
    static final String PAGE_BASE_INIT = com.mornfire.ymondf.sim.progress.ProgressKeys.PAGE_BASE_INIT;

    public interface Store {
        int get();

        void set(int value);
    }

    private final PlayerFlags flags;
    private final Store store;

    public SanityLedger(PlayerFlags flags, Store store) {
        this.flags = flags;
        this.store = store;
    }

    public int ambientDelta(boolean lit, boolean night, double nightFactor) {
        if (lit) {
            return LIGHT_GAIN;
        }
        if (night) {
            return nightFactor > DEEP_NIGHT ? DEEP_NIGHT_DRAIN : NIGHT_DRAIN;
        }
        return DAY_GAIN;
    }

    public int tickAmbient(boolean lit, boolean night, double nightFactor) {
        int before = store.get();
        int after = clamp(before + ambientDelta(lit, night, nightFactor));
        if (after != before) {
            store.set(after);
        }
        return after - before;
    }

    public int settlePages(int held) {
        if (!flags.has(PAGE_BASE_INIT)) {
            flags.setCounter(PAGE_BASELINE, held);
            flags.set(PAGE_BASE_INIT, true);
            return 0;
        }
        int baseline = flags.counter(PAGE_BASELINE);
        int cost = held > baseline ? PAGE_COST * (held - baseline) : 0;
        if (cost > 0) {
            store.set(clamp(store.get() - cost));
        }
        flags.setCounter(PAGE_BASELINE, held);
        return -cost;
    }

    public int baseline() {
        return flags.counter(PAGE_BASELINE);
    }

    public boolean zeroed() {
        return store.get() <= MIN;
    }

    public static int clamp(int value) {
        return Math.max(MIN, Math.min(MAX, value));
    }
}
