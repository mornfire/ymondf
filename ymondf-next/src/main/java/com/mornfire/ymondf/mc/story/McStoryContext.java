package com.mornfire.ymondf.mc.story;

import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.content.story.StoryContext;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public final class McStoryContext implements StoryContext {

    public interface SiteLocator {
        Pos locate(String key);
    }

    private final ServerPlayer player;
    private final ServerLevel level;
    private final SiteLocator sites;

    public McStoryContext(ServerPlayer player, ServerLevel level, SiteLocator sites) {
        this.player = player;
        this.level = level;
        this.sites = sites;
    }

    private StoryProgress progress() {
        return StoryProgress.of(player);
    }

    @Override
    public boolean hasFlag(String key) {
        return progress().hasFlag(key);
    }

    @Override
    public int counter(String key) {
        return progress().getCounter(key);
    }

    @Override
    public int sanity() {
        return progress().getCounter(ProgressKeys.SANITY);
    }

    @Override
    public Pos position() {
        return new Pos(player.getX(), player.getZ());
    }

    @Override
    public double pitch() {
        return player.getXRot();
    }

    @Override
    public long dayTime() {
        return level.getDayTime();
    }

    @Override
    public boolean night() {
        return level.isNight();
    }

    @Override
    public int collectedPages() {
        return progress().getCounter(ProgressKeys.PAGES);
    }

    @Override
    public Pos site(String key) {
        return sites.locate(key);
    }
}
