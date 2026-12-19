package com.mornfire.ymondf.mc.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.quest.KillTracker;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

public final class KillEvents {
    private final QuestCatalog quests;
    private final QuestObjectives objectives;

    public KillEvents(QuestCatalog quests, QuestObjectives objectives) {
        this.quests = quests;
        this.objectives = objectives;
    }

    @SubscribeEvent
    public void onLivingDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer) {
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        String killedId = String.valueOf(BuiltInRegistries.ENTITY_TYPE.getKey(event.getEntity().getType()));
        KillTracker tracker = new KillTracker(quests, objectives, StoryProgressFlags.of(player));
        boolean completed = false;
        for (String questId : objectives.killTargets().keySet()) {
            if (tracker.onKill(questId, killedId) == KillTracker.Result.COMPLETED) {
                completed = true;
            }
        }
        if (completed) {
            QuestSync.send(player);
        }
    }
}
