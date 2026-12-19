package com.mornfire.ymondf.sim.avatar;

import java.util.LinkedHashMap;
import java.util.Map;

public final class SkillCooldowns {
    private final Map<String, Integer> readyAt = new LinkedHashMap<>();

    public void put(String skill, int tick) {
        readyAt.put(skill, tick);
    }

    public boolean ready(String skill, int now) {
        return now >= readyAt.getOrDefault(skill, 0);
    }

    public int remaining(String skill, int now) {
        return Math.max(0, readyAt.getOrDefault(skill, 0) - now);
    }

    public void clear() {
        readyAt.clear();
    }
}
