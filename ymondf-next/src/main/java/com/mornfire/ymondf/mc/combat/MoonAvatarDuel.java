package com.mornfire.ymondf.mc.combat;

public final class MoonAvatarDuel {
    public static final int PHASE_COUNT = 4;

    public static final float PHASE_HEALTH = 375.0F;

    public static final float UNARMED_DAMAGE = 2.0F;

    public static final int BREAK_TICKS = 60;

    public static final float[] ULT_THRESHOLD = {0.80F, 0.55F, 0.30F, 0.05F};

    public static final int ULT_TIMEOUT = 600;

    public static final int ULTIMATE_LEAD_TICKS = 70;

    public static final float FULL_CHARGE = 1.0F;

    public record Hit(boolean applied, boolean phaseAdvanced, float remainingHealth) {
        static Hit ignored() {
            return new Hit(false, false, 0.0F);
        }
    }

    public static Hit applyDamage(int phase, float health, float amount) {
        if (amount <= 0.0F || health <= 0.0F) {
            return Hit.ignored();
        }
        if (health - amount <= 0.0F) {
            if (isFinalPhase(phase)) {
                return new Hit(true, false, 0.0F);
            }
            return new Hit(true, true, PHASE_HEALTH);
        }
        return new Hit(true, false, health - amount);
    }

    public static Hit applyUnarmed(int phase, float health) {
        return applyDamage(phase, health, UNARMED_DAMAGE);
    }

    public static boolean unarmedReady(float attackStrengthScale) {
        return attackStrengthScale >= FULL_CHARGE;
    }

    public static boolean isUnarmedHit(boolean bareHand, float attackStrengthScale) {
        return bareHand && unarmedReady(attackStrengthScale);
    }

    public static boolean shouldStartUltimate(int phase, float health, float maxHealth,
                                              int phaseTicks, boolean ultUsed) {
        if (ultUsed) {
            return false;
        }
        if (phaseTicks >= ULT_TIMEOUT) {
            return true;
        }
        if (maxHealth <= 0.0F) {
            return false;
        }
        return health / maxHealth <= ULT_THRESHOLD[clampPhase(phase)];
    }

    public static int nextPhase(int phase) {
        return Math.min(PHASE_COUNT - 1, Math.max(0, phase) + 1);
    }

    public static boolean isFinalPhase(int phase) {
        return phase >= PHASE_COUNT - 1;
    }

    public static int clampPhase(int phase) {
        return Math.min(PHASE_COUNT - 1, Math.max(0, phase));
    }

    private MoonAvatarDuel() {
    }
}
