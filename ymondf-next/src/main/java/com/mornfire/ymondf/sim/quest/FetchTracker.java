package com.mornfire.ymondf.sim.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestLine;
import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.Optional;
import java.util.function.ToIntFunction;

public final class FetchTracker {
    private final QuestCatalog catalog;
    private final QuestObjectives objectives;
    private final PlayerFlags flags;
    private final ToIntFunction<String> itemCount;

    public FetchTracker(QuestCatalog catalog, QuestObjectives objectives, PlayerFlags flags,
                        ToIntFunction<String> itemCount) {
        this.catalog = catalog;
        this.objectives = objectives;
        this.flags = flags;
        this.itemCount = itemCount;
    }

    public String poll(double x, double y, double z) {
        for (var entry : objectives.dropPoints().entrySet()) {
            String questId = entry.getKey();
            QuestObjectives.BlockPoint point = entry.getValue();
            QuestObjectives.FetchTarget fetch = objectives.fetchTargets().get(questId);
            if (fetch == null) {
                continue;
            }
            if (flags.has(ProgressKeys.quest(questId))) {
                continue;
            }
            Optional<QuestLine> quest = catalog.quest(questId);
            if (quest.isEmpty()) {
                continue;
            }
            if (quest.get().requires().stream().anyMatch(key -> !flags.has(key))) {
                continue;
            }
            if (!point.within(x, y, z, QuestObjectives.DROP_TOLERANCE)) {
                continue;
            }
            if (itemCount.applyAsInt(fetch.itemPath()) < fetch.count()) {
                continue;
            }
            flags.claim(ProgressKeys.quest(questId));
            for (String flag : quest.get().flags()) {
                flags.set(flag, true);
            }
            return questId;
        }
        return null;
    }
}
