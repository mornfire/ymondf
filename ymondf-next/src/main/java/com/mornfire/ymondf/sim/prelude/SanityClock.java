package com.mornfire.ymondf.sim.prelude;

public final class SanityClock {

    public int clock;

    public int nextWhisper;
    public int nextBreath;

    public void advance(int step) {
        clock += step;
    }
}
