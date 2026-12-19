package com.mornfire.ymondf.mc.combat;

public final class WindlessFight {
    public static final int WAIT_TICKS = 40;

    public static final int CONDENSE_TICKS = 90;
    public static final int EXPOSE_TICKS = 60;
    public static final float HIT_CAP = 30.0F;

    public static final int BREAK_STABILITY = 4;

    private final int condenseTicks;

    public WindlessFight() {
        this(CONDENSE_TICKS);
    }

    public WindlessFight(int condenseTicks) {

        this.condenseTicks = condenseTicks > 0 ? condenseTicks : CONDENSE_TICKS;
    }

    public enum Beat {

        WAITING,

        ADVANCING,

        BROKEN
    }

    public record TickInput(float health, int shelteredPlayers) {
    }

    public record TickOutput(Beat beat, boolean changed, boolean byShelter, int exposureLeft) {
    }

    public record HitInput(float amount, boolean playerSource) {
    }

    public record HitOutput(float damage, boolean accepted, int exposureLeft) {
    }

    private Beat beat = Beat.WAITING;
    private int beatTicks;
    private int exposureTicks;
    private int stability;

    public void reset() {
        this.beat = Beat.WAITING;
        this.beatTicks = 0;
        this.exposureTicks = 0;
        this.stability = 0;
    }

    public Beat beat() {
        return this.beat;
    }

    public int exposureTicks() {
        return this.exposureTicks;
    }

    public boolean damageable() {
        return this.beat == Beat.BROKEN || this.exposureTicks > 0;
    }

    public TickOutput tick(TickInput input) {
        if (this.exposureTicks > 0) {
            this.exposureTicks--;
        }
        boolean byShelter = false;
        boolean changed = false;
        switch (this.beat) {
            case WAITING -> {
                if (++this.beatTicks >= WAIT_TICKS) {
                    this.beat = Beat.ADVANCING;
                    this.beatTicks = 0;
                    changed = true;
                }
            }
            case ADVANCING -> {
                if (input.shelteredPlayers() > 0) {
                    int before = this.stability / BREAK_STABILITY;
                    this.stability += input.shelteredPlayers();
                    if (this.stability / BREAK_STABILITY > before) {
                        this.beat = Beat.BROKEN;
                        this.beatTicks = 0;
                        byShelter = true;
                        changed = true;
                    }
                }
                if (!changed && ++this.beatTicks >= this.condenseTicks) {
                    this.beat = Beat.BROKEN;
                    this.beatTicks = 0;
                    changed = true;
                }
            }
            case BROKEN -> {
                if (++this.beatTicks >= this.condenseTicks) {
                    this.beat = Beat.ADVANCING;
                    this.beatTicks = 0;
                    changed = true;
                }
            }
            default -> this.beat = Beat.WAITING;
        }
        return new TickOutput(this.beat, changed, byShelter, this.exposureTicks);
    }

    public void expose() {
        this.exposureTicks = EXPOSE_TICKS;
    }

    public HitOutput hit(HitInput input) {
        if (!input.playerSource() || !damageable()) {
            return new HitOutput(0.0F, false, this.exposureTicks);
        }
        float damage = Math.min(Math.max(input.amount(), 0.0F), HIT_CAP);
        if (damage <= 0.0F) {
            return new HitOutput(0.0F, false, this.exposureTicks);
        }

        this.stability++;
        return new HitOutput(damage, true, this.exposureTicks);
    }
}
