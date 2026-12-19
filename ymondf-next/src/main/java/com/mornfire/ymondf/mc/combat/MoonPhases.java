package com.mornfire.ymondf.mc.combat;

public enum MoonPhases {
    NEW_MOON("new_moon", 0.75F, -1, -1, -1),
    FIRST_QUARTER("first_quarter", 0.50F, 0, 0, -1),
    FULL_MOON("full_moon", 0.25F, 0, -1, 0),
    LAST_QUARTER("last_quarter", 0.0F, 0, 0, 0);

    public static final int BATCH = 6;

    public static final float PER_KILL_DAMAGE = 0.008F;

    private final String id;
    private final float lowerBound;
    private final int strengthAmplifier;
    private final int healthAmplifier;
    private final int speedAmplifier;

    MoonPhases(String id, float lowerBound, int strengthAmplifier, int healthAmplifier,
               int speedAmplifier) {
        this.id = id;
        this.lowerBound = lowerBound;
        this.strengthAmplifier = strengthAmplifier;
        this.healthAmplifier = healthAmplifier;
        this.speedAmplifier = speedAmplifier;
    }

    public String id() {
        return this.id;
    }

    public float lowerBound() {
        return this.lowerBound;
    }

    public int strengthAmplifier() {
        return this.strengthAmplifier;
    }

    public int healthAmplifier() {
        return this.healthAmplifier;
    }

    public int speedAmplifier() {
        return this.speedAmplifier;
    }

    public static MoonPhases of(float progress) {
        for (MoonPhases phase : values()) {
            if (progress > phase.lowerBound) {
                return phase;
            }
        }
        return LAST_QUARTER;
    }
}
