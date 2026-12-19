package com.mornfire.ymondf.mc.story;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.story.StoryChainCatalog;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.quest.QuestBoard;
import com.mornfire.ymondf.sim.story.StoryRunner;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class StoryTickDriver {
    private static final Logger LOG = LoggerFactory.getLogger("ymondf");
    private static final int STEP = 20;

    private final QuestCatalog quests;

    public StoryTickDriver(QuestCatalog quests) {
        this.quests = quests;
    }

    @Deprecated
    public StoryTickDriver(StoryChainCatalog ignored, QuestCatalog quests) {
        this(quests);
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % STEP != 0) {
            return;
        }
        StoryChainCatalog chains = StoryRuntime.current();
        if (chains.nodes().isEmpty()) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (player.isSpectator() || !(player.level() instanceof ServerLevel level)
                    || level.dimension() != Level.OVERWORLD) {
                continue;
            }
            tickPlayer(player, level, chains);
        }
    }

    private void tickPlayer(ServerPlayer player, ServerLevel level, StoryChainCatalog chains) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        QuestBoard board = new QuestBoard(quests, flags);
        McStoryContext context = new McStoryContext(player, level,
                new com.mornfire.ymondf.mc.world.SiteLocatorImpl(level));
        GmldActionSink sink = new GmldActionSink(player, level, board);
        StoryRunner runner = new StoryRunner(chains, flags, context, sink,
                () -> Cutscenes.isPlaying(player) || Dialogues.isTalking(player),
                (nodeId, error) -> LOG.error("[story] 节点 {} 执行失败", nodeId, error));
        runner.tick();
    }
}
