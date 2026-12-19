package com.mornfire.ymondf.sim.archive;

import com.mornfire.ymondf.sim.progress.PlayerFlags;

public final class ConfirmRule {

    public static final String FLAG_GRANTED = "ymondf:archive_granted";

    public static final double RANGE = 8.0D;

    public enum Outcome {

        CONFIRM,

        NO_DOSSIER,

        NOT_GRANTED,

        ALREADY_CONFIRMED,

        TOO_FAR
    }

    public record Input(boolean granted, boolean confirmed, boolean holdsDossier,
                        double distanceSqr) {

        public static Input of(PlayerFlags flags, boolean confirmed, boolean holdsDossier,
                               double distanceSqr) {
            return new Input(flags.has(FLAG_GRANTED), confirmed, holdsDossier, distanceSqr);
        }
    }

    public static Outcome decide(Input input) {
        if (!input.holdsDossier()) {
            return Outcome.NO_DOSSIER;
        }
        if (!input.granted()) {
            return Outcome.NOT_GRANTED;
        }
        if (input.confirmed()) {
            return Outcome.ALREADY_CONFIRMED;
        }

        if (!(input.distanceSqr() < RANGE * RANGE)) {
            return Outcome.TOO_FAR;
        }
        return Outcome.CONFIRM;
    }

    public static boolean canConfirm(Input input) {
        return decide(input) == Outcome.CONFIRM;
    }

    private ConfirmRule() {
    }
}
