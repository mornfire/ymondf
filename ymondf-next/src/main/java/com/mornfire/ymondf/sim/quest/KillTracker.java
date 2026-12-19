package com.mornfire.ymondf.sim.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestLine;
import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.Optional;

public final class KillTracker {
    public enum Result {
        IGNORED, COUNTED, COMPLETED
    }

    private final QuestCatalog catalog;
    private final QuestObjectives objectives;
    private final PlayerFlags flags;

    public KillTracker(QuestCatalog catalog, QuestObjectives objectives, PlayerFlags flags) {
        this.catalog = catalog;
        this.objectives = objectives;
        this.flags = flags;
    }

    public Result onKill(String questId, String killedEntityId) {
        QuestObjectives.KillTarget target = objectives.killTargets().get(questId);
        if (target == null || !target.entityId().equals(killedEntityId)) {
            return Result.IGNORED;
        }
        if (flags.has(ProgressKeys.quest(questId))) {
            return Result.IGNORED;
        }
        Optional<QuestLine> quest = catalog.quest(questId);
        if (quest.isEmpty()) {
            return Result.IGNORED;
        }
        if (quest.get().requires().stream().anyMatch(key -> !flags.has(key))) {
            return Result.IGNORED;
        }
        String counterKey = ProgressKeys.kills(questId);
        int kills = flags.counter(counterKey) + 1;
        flags.setCounter(counterKey, kills);
        if (kills < target.count()) {
            return Result.COUNTED;
        }
        flags.claim(ProgressKeys.quest(questId));
        for (String flag : quest.get().flags()) {
            flags.set(flag, true);
        }
        return Result.COMPLETED;
    }

    public int requiredKills(String questId) {
        QuestObjectives.KillTarget target = objectives.killTargets().get(questId);
        return target == null ? -1 : target.count();
    }
}
