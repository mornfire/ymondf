package com.mornfire.ymondf.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TickSchedulerTest {
    @Test
    void runsDelayedJobOnce() {
        TickScheduler scheduler = new TickScheduler();
        List<String> fired = new ArrayList<>();
        scheduler.after(3, () -> fired.add("once"));

        for (int index = 0; index < 5; index++) {
            scheduler.tick();
        }

        assertEquals(List.of("once"), fired);
        assertEquals(0, scheduler.pending());
    }

    @Test
    void repeatingJobReschedulesItself() {
        TickScheduler scheduler = new TickScheduler();
        List<Long> ticks = new ArrayList<>();
        scheduler.every(4, () -> ticks.add(scheduler.currentTick()));

        for (int index = 0; index < 12; index++) {
            scheduler.tick();
        }

        assertEquals(List.of(4L, 8L, 12L), ticks);
        assertEquals(1, scheduler.pending());
    }

    @Test
    void jobQueuedDuringTickWaitsForNextBoundary() {
        TickScheduler scheduler = new TickScheduler();
        List<String> fired = new ArrayList<>();
        scheduler.after(1, () -> {
            fired.add("outer");
            scheduler.after(1, () -> fired.add("inner"));
        });

        scheduler.tick();
        assertEquals(List.of("outer"), fired);
        scheduler.tick();
        assertEquals(List.of("outer", "inner"), fired);
    }

    @Test
    void rejectsNonPositiveIntervals() {
        TickScheduler scheduler = new TickScheduler();
        assertThrows(IllegalArgumentException.class, () -> scheduler.every(0, () -> { }));
        assertThrows(IllegalArgumentException.class, () -> scheduler.after(-1, () -> { }));
    }
}
