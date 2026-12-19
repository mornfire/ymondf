package com.mornfire.ymondf.sim.prelude;

import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

public final class PreludeSteps {
    public record Step(String id, Predicate<PlayerFlags> condition) {
        public boolean done(PlayerFlags flags) {
            return condition.test(flags);
        }
    }

    private static final String FLAG_DREAM = "ymondf:prelude_dream";

    private static final String FLAG_JOINED = "ymondf:prelude_joined";

    private static final String FLAG_WELL = "ymondf:prelude_well";

    private static final String FLAG_CORRIDOR = "ymondf:prelude_corridor";

    private static final String FLAG_ALTAR = "ymondf:prelude_altar";

    private static final List<Step> STEPS = List.of(
            new Step("dream", flag(FLAG_DREAM)),
            new Step("ring", flag(ProgressKeys.MUTATION)),
            new Step("station_a", flag("ymondf:node.station_a")),
            new Step("station_b", flag("ymondf:node.station_b")),
            new Step("station_c", flag("ymondf:node.station_c")),
            new Step("pages", flag(FLAG_JOINED)),
            new Step("well", flag(FLAG_WELL)),
            new Step("corridor", flag(FLAG_CORRIDOR)),
            new Step("three", flag("ymondf:node.three_reports")),
            new Step("altar_stone", flag("ymondf:node.altar_stone")),
            new Step("altar_amethyst", flag("ymondf:node.altar_amethyst")),
            new Step("midnight", flag(FLAG_ALTAR)),
            new Step("cine_door", flag("ymondf:chain.cine_door")),
            new Step("cine_nail", flag("ymondf:chain.cine_nail")),
            new Step("cine_wax", flag("ymondf:chain.cine_wax")),
            new Step("cine_well", flag("ymondf:chain.cine_well")),
            new Step("cine_corridor", flag("ymondf:chain.cine_corridor")),
            new Step("cine_ledger", flag("ymondf:chain.cine_ledger")),
            new Step("cine_shard", flag("ymondf:chain.cine_shard")),
            new Step("cine_after", flag("ymondf:chain.cine_after")),

            new Step("windless", flag("ymondf:windless_defeated")));

    private static final List<String> IDS = STEPS.stream().map(Step::id).toList();

    public static List<String> ids() {
        return IDS;
    }

    public static List<String> completed(PlayerFlags flags) {
        List<String> done = new ArrayList<>(STEPS.size());
        for (Step step : STEPS) {
            if (step.done(flags)) {
                done.add(step.id());
            }
        }
        return List.copyOf(done);
    }

    public static Optional<String> current(PlayerFlags flags) {
        for (Step step : STEPS) {
            if (!step.done(flags)) {
                return Optional.of(step.id());
            }
        }
        return Optional.empty();
    }

    public static int total() {
        return STEPS.size();
    }

    public static Predicate<PlayerFlags> flag(String key) {
        return flags -> flags.has(key);
    }

    public static Predicate<PlayerFlags> counter(String key, int min) {
        return flags -> flags.counter(key) >= min;
    }

    private PreludeSteps() {
    }
}
