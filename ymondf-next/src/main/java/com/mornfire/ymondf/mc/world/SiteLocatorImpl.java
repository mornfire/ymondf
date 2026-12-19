package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.content.story.StoryContext;
import com.mornfire.ymondf.mc.story.McStoryContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

public final class SiteLocatorImpl implements McStoryContext.SiteLocator {
    private final ServerLevel level;

    public SiteLocatorImpl(ServerLevel level) {
        this.level = level;
    }

    @Override
    public StoryContext.Pos locate(String key) {
        BlockPos pos = SiteData.get(level).get(key);
        return new StoryContext.Pos(pos.getX(), pos.getZ());
    }
}
