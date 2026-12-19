package com.mornfire.ymondf.mc.archive;

import com.mornfire.ymondf.sim.archive.ConfirmRule;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import net.minecraft.core.BlockPos;

public final class ReceptionSites {
    public static final String KEY_X = "ymondf:reception_x";
    public static final String KEY_Y = "ymondf:reception_y";
    public static final String KEY_Z = "ymondf:reception_z";

    public static BlockPos getOrNull(PlayerFlags flags) {
        int x = flags.counter(KEY_X);
        int y = flags.counter(KEY_Y);
        int z = flags.counter(KEY_Z);
        if (x == 0 && y == 0 && z == 0) {
            return null;
        }
        return new BlockPos(x, y, z);
    }

    public static void write(PlayerFlags flags, BlockPos anchor) {
        if (anchor == null) {
            return;
        }
        flags.setCounter(KEY_X, anchor.getX());
        flags.setCounter(KEY_Y, anchor.getY());
        flags.setCounter(KEY_Z, anchor.getZ());
    }

    public static boolean withinReach(BlockPos playerPos, BlockPos reception) {
        if (playerPos == null || reception == null) {
            return false;
        }
        return distanceSqr(playerPos, reception) < ConfirmRule.RANGE * ConfirmRule.RANGE;
    }

    public static double distanceSqr(BlockPos from, BlockPos to) {
        return from.distSqr(to);
    }

    private ReceptionSites() {
    }
}
