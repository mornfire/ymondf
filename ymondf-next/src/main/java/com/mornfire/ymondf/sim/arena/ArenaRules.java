package com.mornfire.ymondf.sim.arena;

public final class ArenaRules {

    public static final int SITE_HALF = 40;

    public static final int GUARD_HEIGHT = 48;

    public enum Kind {
        AIR, BARRIER, BEDROCK, BLACK_WOOL, TINTED_GLASS, FIRE, LAVA, OTHER;

        public boolean scenery() {
            return this == BLACK_WOOL || this == TINTED_GLASS || this == FIRE || this == LAVA
                    || this == BARRIER;
        }
    }

    public interface WorldView {
        boolean moonDimension();

        boolean overworld();

        int groundY();

        int minBuildHeight();
    }

    private final int siteX;
    private final int siteZ;

    public ArenaRules(int siteX, int siteZ) {
        this.siteX = siteX;
        this.siteZ = siteZ;
    }

    public boolean protects(WorldView world, int x, int y, int z) {
        if (world.moonDimension()) {
            return true;
        }
        if (!world.overworld()) {
            return false;
        }
        double dx = x - siteX;
        double dz = z - siteZ;
        if (dx * dx + dz * dz > (double) SITE_HALF * SITE_HALF) {
            return false;
        }
        return y >= world.minBuildHeight() && y <= world.groundY() + GUARD_HEIGHT;
    }

    public boolean canWrite(WorldView world, int x, int y, int z, Kind current, Kind next,
                            boolean mechanicWindowOpen) {
        if (!protects(world, x, y, z)) {
            return true;
        }
        if (next == null) {
            return false;
        }
        if (current == Kind.BARRIER || current == Kind.BEDROCK) {
            return false;
        }
        if (mechanicWindowOpen) {
            return true;
        }
        return current == Kind.AIR && next.scenery();
    }

    public boolean canBreak(WorldView world, int x, int y, int z, Kind state) {
        if (!protects(world, x, y, z)) {
            return true;
        }
        return state == Kind.BLACK_WOOL || state == Kind.TINTED_GLASS;
    }

    public static final class MechanicWindow {
        private long openedAt = Long.MIN_VALUE;

        public void openAt(long gameTime) {
            this.openedAt = gameTime;
        }

        public boolean isOpen(long gameTime) {
            return gameTime <= openedAt;
        }
    }
}
