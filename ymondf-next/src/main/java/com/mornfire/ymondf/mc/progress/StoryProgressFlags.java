package com.mornfire.ymondf.mc.progress;

import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import net.minecraft.server.level.ServerPlayer;

public final class StoryProgressFlags implements PlayerFlags {
    private final StoryProgress progress;

    private StoryProgressFlags(StoryProgress progress) {
        this.progress = progress;
    }

    public static StoryProgressFlags of(ServerPlayer player) {
        return new StoryProgressFlags(StoryProgress.of(player));
    }

    @Override
    public boolean has(String key) {
        return progress.hasFlag(key);
    }

    @Override
    public boolean set(String key, boolean value) {
        return progress.setFlag(key, value);
    }

    @Override
    public boolean claim(String key) {

        return progress.setFlag(key);
    }

    @Override
    public int counter(String key) {
        return progress.getCounter(key);
    }

    @Override
    public void setCounter(String key, int value) {
        progress.setCounter(key, value);
    }

    @Override
    public void addCounter(String key, int amount) {
        progress.addCounter(key, amount);
    }
}
