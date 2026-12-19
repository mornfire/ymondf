package com.mornfire.ymondf.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public final class TickScheduler {
    public record Job(long dueTick, long interval, Runnable action) {
        boolean repeating() {
            return interval > 0L;
        }
    }

    private final List<Job> jobs = new ArrayList<>();
    private long tick;

    public void every(long intervalTicks, Runnable action) {
        requirePositive(intervalTicks);
        jobs.add(new Job(tick + intervalTicks, intervalTicks, action));
    }

    public void after(long delayTicks, Runnable action) {
        requirePositive(delayTicks);
        jobs.add(new Job(tick + delayTicks, 0L, action));
    }

    public int tick() {
        tick++;
        List<Job> due = null;
        for (Iterator<Job> it = jobs.iterator(); it.hasNext(); ) {
            Job job = it.next();
            if (job.dueTick() > tick) {
                continue;
            }
            if (due == null) {
                due = new ArrayList<>(4);
            }
            due.add(job);
            if (!job.repeating()) {
                it.remove();
            }
        }
        if (due == null) {
            return 0;
        }
        for (Job job : due) {
            if (job.repeating()) {
                reschedule(job);
            }
            job.action().run();
        }
        return due.size();
    }

    private void reschedule(Job job) {
        for (int index = 0; index < jobs.size(); index++) {
            if (jobs.get(index) == job) {
                jobs.set(index, new Job(tick + job.interval(), job.interval(), job.action()));
                return;
            }
        }
    }

    public long currentTick() {
        return tick;
    }

    public int pending() {
        return jobs.size();
    }

    public void clear() {
        jobs.clear();
        tick = 0L;
    }

    private static void requirePositive(long ticks) {
        if (ticks <= 0L) {
            throw new IllegalArgumentException("ticks must be positive: " + ticks);
        }
    }
}
