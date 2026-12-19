package com.mornfire.ymondf.sim.prelude;

public final class MoonGazeCharge {
    public int charge;
    public int cooldown;

    public void tick() {
        if (cooldown > 0) {
            cooldown--;
        }
    }

    public boolean ready() {
        return cooldown <= 0;
    }
}
