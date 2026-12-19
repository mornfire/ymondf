package com.mornfire.ymondf.content.quest;

import java.util.Map;

public record QuestObjectives(Map<String, BlockPoint> dropPoints,
                              Map<String, KillTarget> killTargets,
                              Map<String, FetchTarget> fetchTargets) {

    public record BlockPoint(int x, int y, int z) {
        public boolean within(double px, double py, double pz, double tolerance) {
            double dx = px - x;
            double dy = py - y;
            double dz = pz - z;
            return dx * dx + dy * dy + dz * dz <= tolerance * tolerance;
        }
    }

    public record KillTarget(String entityId, int count) {
    }

    public record FetchTarget(String itemPath, int count) {
    }

    public static final double DROP_TOLERANCE = 6.0D;

    public static QuestObjectives defaults() {
        Map<String, BlockPoint> drops = Map.of(
                "mw_11", new BlockPoint(280, 100, -260),
                "mw_13", new BlockPoint(340, 100, 300),
                "mw_15", new BlockPoint(-320, 100, 120),
                "mw_17", new BlockPoint(280, 100, -260),
                "mw_20", new BlockPoint(420, 100, -380),
                "mw_26", new BlockPoint(420, 100, -380),
                "mw_30", new BlockPoint(340, 100, 300),
                "mw_34", new BlockPoint(1180, 100, -960),
                "mw_37", new BlockPoint(420, 100, -380),
                "mw_24", new BlockPoint(-320, 100, 120));
        Map<String, KillTarget> kills = Map.of(
                "mw_21", new KillTarget("minecraft:husk", 6),
                "mw_23", new KillTarget("minecraft:phantom", 8),
                "mw_25", new KillTarget("minecraft:breeze", 4),
                "mw_27", new KillTarget("minecraft:vex", 5),
                "mw_29", new KillTarget("minecraft:stray", 7),
                "mw_31", new KillTarget("minecraft:husk", 6),
                "mw_33", new KillTarget("minecraft:breeze", 8),
                "mw_35", new KillTarget("minecraft:stray", 5),
                "mw_38", new KillTarget("minecraft:vex", 6),
                "mw_40", new KillTarget("ymondf:windless", 1));
        Map<String, FetchTarget> fetches = Map.of(
                "mw_11", new FetchTarget("paper", 1),
                "mw_13", new FetchTarget("shears", 1),
                "mw_15", new FetchTarget("amethyst_shard", 1),
                "mw_17", new FetchTarget("lead", 1),
                "mw_20", new FetchTarget("paper", 1),
                "mw_26", new FetchTarget("paper", 1),
                "mw_30", new FetchTarget("paper", 1),
                "mw_34", new FetchTarget("stone", 5),
                "mw_37", new FetchTarget("glass_bottle", 1),
                "mw_24", new FetchTarget("flint", 1));
        return new QuestObjectives(drops, kills, fetches);
    }
}
