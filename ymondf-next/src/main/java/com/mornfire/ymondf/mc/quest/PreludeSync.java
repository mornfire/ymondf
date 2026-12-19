package com.mornfire.ymondf.mc.quest;

import com.mornfire.ymondf.mc.net.QuestSyncPayload;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.prelude.PreludeSteps;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PreludeSync {
    private static final Map<UUID, String> LAST_SENT = new HashMap<>();

    public static void send(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        List<String> steps = PreludeSteps.ids();
        List<String> done = PreludeSteps.completed(flags);
        int completed = done.size();

        String objective = PreludeSteps.current(flags)
                .map(id -> "ymondf.quest.step." + (steps.indexOf(id) + 1))
                .orElse("ymondf.quest.all_done");
        StringBuilder text = new StringBuilder(32 + done.size() * 12);
        text.append("prelude|").append(completed).append('|').append(objective).append('|');
        QuestSync.appendJoined(text, done);
        String signature = text.toString();
        if (signature.equals(LAST_SENT.get(player.getUUID()))) {
            return;
        }
        LAST_SENT.put(player.getUUID(), signature);
        PacketDistributor.sendToPlayer(player,
                new QuestSyncPayload(completed, steps.size(), objective, false, done, steps));
    }

    public static void forget(UUID id) {
        LAST_SENT.remove(id);
    }

    public static void clear() {
        LAST_SENT.clear();
    }

    private PreludeSync() {
    }
}
