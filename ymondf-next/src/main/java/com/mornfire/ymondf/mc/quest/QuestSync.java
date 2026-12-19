package com.mornfire.ymondf.mc.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestLine;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.combat.WindlessRewards;
import com.mornfire.ymondf.mc.net.QuestSyncPayload;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.quest.QuestBoard;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class QuestSync {
    private static final Map<UUID, String> LAST_SENT = new HashMap<>();

    private static QuestCatalog cachedCatalog;
    private static List<String> cachedSteps;

    public static void send(ServerPlayer player) {
        QuestCatalog quests = YmondfMod.services().find(QuestCatalog.class).orElse(null);
        if (quests == null) {
            return;
        }
        PlayerFlags flags = StoryProgressFlags.of(player);
        boolean mwChapter = flags.has(WindlessRewards.FLAG_MOON_DONE);
        if (!mwChapter) {

            PreludeSync.send(player);
            return;
        }

        QuestBoard board = new QuestBoard(quests, flags);
        List<String> steps = stepIds(quests);
        List<String> done = board.completed();
        int total = steps.size();
        int stage = done.size();
        String objective = objectiveKey(board, quests, done, total);
        StringBuilder signature = new StringBuilder(32 + done.size() * 12);
        signature.append("mw|").append(stage).append('|').append(total).append('|')
                .append(objective).append('|');
        appendJoined(signature, done);
        if (!changed(player, signature.toString())) {
            return;
        }
        PacketDistributor.sendToPlayer(player,
                new QuestSyncPayload(stage, total, objective, true, done, steps));
    }

    private static List<String> stepIds(QuestCatalog quests) {
        if (quests == cachedCatalog) {
            return cachedSteps;
        }
        List<String> ids = quests.quests().stream().map(QuestLine::id).toList();
        cachedCatalog = quests;
        cachedSteps = ids;
        return ids;
    }

    static void appendJoined(StringBuilder builder, List<String> values) {
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(values.get(i));
        }
    }

    private static boolean changed(ServerPlayer player, String signature) {
        if (signature.equals(LAST_SENT.get(player.getUUID()))) {
            return false;
        }
        LAST_SENT.put(player.getUUID(), signature);
        return true;
    }

    private static String objectiveKey(QuestBoard board, QuestCatalog quests, List<String> done,
            int total) {

        for (QuestLine quest : quests.quests()) {
            if (!board.isDone(quest.id()) && board.hasAll(quest)) {
                return "ymondf.quest." + quest.id() + ".objective";
            }
        }
        if (done.size() >= total) {
            return "ymondf.quest.all_done";
        }

        for (QuestLine quest : quests.quests()) {
            if (!done.contains(quest.id())) {
                return "ymondf.quest." + quest.id() + ".objective";
            }
        }
        return "ymondf.quest.all_done";
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            LAST_SENT.remove(player.getUUID());
            PreludeSync.forget(player.getUUID());
            send(player);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST_SENT.remove(event.getEntity().getUUID());
        PreludeSync.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LAST_SENT.clear();
        PreludeSync.clear();
    }

    private QuestSync() {
    }
}
