package com.mornfire.ymondf.sim.quest;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestLine;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class QuestBoard {
    public enum State {
        LOCKED, AVAILABLE, COMPLETED
    }

    private final QuestCatalog catalog;
    private final PlayerFlags flags;

    public QuestBoard(QuestCatalog catalog, PlayerFlags flags) {
        this.catalog = catalog;
        this.flags = flags;
    }

    public State state(String questId) {
        Optional<QuestLine> quest = catalog.quest(questId);
        if (quest.isEmpty()) {
            return State.LOCKED;
        }
        if (isDone(questId)) {
            return State.COMPLETED;
        }
        return hasAll(quest.get()) ? State.AVAILABLE : State.LOCKED;
    }

    public boolean isDone(String questId) {
        return flags.has(ProgressKeys.quest(questId));
    }

    public boolean hasAll(QuestLine quest) {
        for (String required : quest.requires()) {
            if (!flags.has(required)) {
                return false;
            }
        }
        return true;
    }

    public List<QuestLine> available() {
        List<QuestLine> result = new ArrayList<>();
        for (QuestLine quest : catalog.quests()) {
            if (hasAll(quest) && !isDone(quest.id())) {
                result.add(quest);
            }
        }
        return result;
    }

    public List<String> completed() {
        List<String> done = new ArrayList<>();
        for (QuestLine quest : catalog.quests()) {
            if (isDone(quest.id())) {
                done.add(quest.id());
            }
        }
        return done;
    }

    public boolean complete(String questId) {
        Optional<QuestLine> found = catalog.quest(questId);
        if (found.isEmpty()) {
            return false;
        }
        if (!flags.claim(ProgressKeys.quest(questId))) {
            return false;
        }
        for (String flag : found.get().flags()) {
            flags.set(flag, true);
        }
        return true;
    }

    public QuestCatalog catalog() {
        return catalog;
    }
}
