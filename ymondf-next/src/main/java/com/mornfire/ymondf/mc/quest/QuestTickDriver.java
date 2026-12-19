package com.mornfire.ymondf.mc.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.quest.FetchTracker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

public final class QuestTickDriver {
    private static final int STEP = 20;

    private final QuestCatalog quests;
    private final QuestObjectives objectives;

    public QuestTickDriver(QuestCatalog quests, QuestObjectives objectives) {
        this.quests = quests;
        this.objectives = objectives;
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % STEP != 0) {
            return;
        }
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
                continue;
            }
            FetchTracker tracker = new FetchTracker(quests, objectives,
                    StoryProgressFlags.of(player), path -> countItem(player, path));
            tracker.poll(player.getX(), player.getY(), player.getZ());

            QuestSync.send(player);
        }
    }

    private static int countItem(ServerPlayer player, String path) {
        int total = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()
                    && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals(path)) {
                total += stack.getCount();
            }
        }
        return total;
    }
}
