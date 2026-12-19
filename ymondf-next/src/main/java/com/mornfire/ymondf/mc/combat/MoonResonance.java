package com.mornfire.ymondf.mc.combat;

public final class MoonResonance {

    public static final int PERIOD = 600;

    public static final int DURATION = 120;

    public static final int KILL_SHORTEN = 40;

    public static final int NONE = -1;

    public static final int MAX_AMPLIFIER = maxPhaseAmplifier();

    public enum Step {
        IDLE, STARTED, TICKING, ENDED
    }

    public record Buff(int strength, int health, int speed) {
        public boolean any() {
            return strength >= 0 || health >= 0 || speed >= 0;
        }
    }

    private int cooldown = PERIOD;
    private int remaining;

    private MoonPhases phase;

    public Step tick(MoonPhases current) {
        if (this.cooldown > 0) {
            this.cooldown--;
        }
        if (this.remaining > 0) {
            if (--this.remaining == 0) {
                this.phase = null;
                return Step.ENDED;
            }
            return Step.TICKING;
        }
        if (this.cooldown > 0) {
            return Step.IDLE;
        }
        this.cooldown = PERIOD;
        this.remaining = DURATION;
        this.phase = current;
        return Step.STARTED;
    }

    public Step interrupt() {
        if (this.remaining <= 0) {
            return Step.IDLE;
        }
        this.remaining -= KILL_SHORTEN;
        if (this.remaining <= 0) {
            this.remaining = 0;
            this.phase = null;
            return Step.ENDED;
        }
        return Step.TICKING;
    }

    public boolean active() {
        return this.remaining > 0;
    }

    public int remaining() {
        return this.remaining;
    }

    public Buff buff() {
        return buffOf(this.phase);
    }

    public void cancel() {
        this.remaining = 0;
        this.cooldown = PERIOD;
        this.phase = null;
    }

    public static Buff buffOf(MoonPhases phase) {
        if (phase == null) {
            return new Buff(NONE, NONE, NONE);
        }
        int strength = MAX_AMPLIFIER;
        int speed = phase == MoonPhases.NEW_MOON ? NONE : MAX_AMPLIFIER;
        int health = phase == MoonPhases.LAST_QUARTER ? MAX_AMPLIFIER : NONE;
        return new Buff(strength, health, speed);
    }

    private static int maxPhaseAmplifier() {
        int max = NONE;
        for (MoonPhases phase : MoonPhases.values()) {
            max = Math.max(max, phase.strengthAmplifier());
            max = Math.max(max, phase.healthAmplifier());
            max = Math.max(max, phase.speedAmplifier());
        }
        return max;
    }
}
