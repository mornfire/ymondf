package com.mornfire.ymondf.sim.archive;

import com.mornfire.ymondf.sim.progress.PlayerFlags;

public final class PageLedger {
    private final PlayerFlags flags;

    public PageLedger(PlayerFlags flags) {
        this.flags = flags;
    }

    public static String key(int number) {
        return "ymondf:archived." + number;
    }

    public boolean archived(int number) {
        return flags.has(key(number));
    }

    public boolean file(int number) {
        return flags.claim(key(number));
    }

    public int count(int total) {
        int archived = 0;
        for (int number = 1; number <= total; number++) {
            if (archived(number)) {
                archived++;
            }
        }
        return archived;
    }
}
