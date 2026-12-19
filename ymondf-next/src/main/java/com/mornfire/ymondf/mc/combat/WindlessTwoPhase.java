package com.mornfire.ymondf.mc.combat;

import java.util.ArrayList;
import java.util.List;

public final class WindlessTwoPhase {
    public static final int CORE_COUNT = 3;
    public static final int ROTATE_TICKS = 20 * 20;
    public static final int FIELD_TICKS = 20 * 10;
    public static final int EYE_TICKS = 20 * 25;
    public static final int SKILL_TICKS = 20 * 11;
    public static final int FIRST_FIELD_TICKS = 60;
    public static final int FIRST_EYE_TICKS = 100;
    public static final int FIRST_SKILL_TICKS = 20 * 8;

    public static final int SKILL_COUNT = 18;
    public static final double EYE_RADIUS = 7.0D;

    public static final float EYE_DAMAGE = 2.0F;

    public enum Command {
        ROTATE_CORES, SPAWN_FIELD, MOVE_EYE, CAST_SKILL
    }

    public record TickInput(double distanceToEye, int aliveCores) {
    }

    public record TickOutput(int activeSlot, List<Command> commands, int skillIndex, float eyeDamage) {
    }

    public record CoreHit(boolean charging) {
    }

    public record CoreHitResult(boolean forwardToBoss, boolean dormantHint) {
    }

    private int rotateTimer;
    private int fieldTimer;
    private int eyeTimer;
    private int skillTimer;
    private int skillIndex;
    private int activeSlot;
    private double eyeShrink = 1.0D;

    public void begin() {
        this.rotateTimer = ROTATE_TICKS;
        this.fieldTimer = FIRST_FIELD_TICKS;
        this.eyeTimer = FIRST_EYE_TICKS;
        this.skillTimer = FIRST_SKILL_TICKS;
        this.skillIndex = 0;
        this.activeSlot = 0;
        this.eyeShrink = 1.0D;
    }

    public int activeSlot() {
        return this.activeSlot;
    }

    public void shrinkEye(double factor) {
        this.eyeShrink = factor;
    }

    public TickOutput tick(TickInput input) {
        List<Command> commands = new ArrayList<>(4);
        int cast = -1;
        if (--this.rotateTimer <= 0) {
            this.rotateTimer = ROTATE_TICKS;
            this.activeSlot = (this.activeSlot + 1) % Math.max(1, input.aliveCores());
            commands.add(Command.ROTATE_CORES);
        }
        if (--this.fieldTimer <= 0) {
            this.fieldTimer = FIELD_TICKS;
            commands.add(Command.SPAWN_FIELD);
        }
        if (--this.eyeTimer <= 0) {
            this.eyeTimer = EYE_TICKS;
            commands.add(Command.MOVE_EYE);
        }
        if (--this.skillTimer <= 0) {
            this.skillTimer = SKILL_TICKS;
            cast = this.skillIndex % SKILL_COUNT;
            this.skillIndex++;
            commands.add(Command.CAST_SKILL);
        }
        float eyeDamage = input.distanceToEye() > EYE_RADIUS * this.eyeShrink
                ? EYE_DAMAGE / 2.0F : 0.0F;
        return new TickOutput(this.activeSlot, List.copyOf(commands), cast, eyeDamage);
    }

    public CoreHitResult hitCore(CoreHit hit) {
        return hit.charging() ? new CoreHitResult(true, false) : new CoreHitResult(false, true);
    }
}
