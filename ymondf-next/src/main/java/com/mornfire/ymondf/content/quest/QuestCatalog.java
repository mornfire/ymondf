package com.mornfire.ymondf.content.quest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class QuestCatalog {
    private final List<QuestLine> quests;
    private final Map<String, QuestLine> byId;

    private QuestCatalog(List<QuestLine> quests, Map<String, QuestLine> byId) {
        this.quests = List.copyOf(quests);
        this.byId = Map.copyOf(byId);
    }

    public static QuestCatalog load(JsonSource source, String directory, LoadReport report) {
        List<QuestLine> all = new ArrayList<>();
        for (Map.Entry<String, String> entry : source.read(directory).entrySet()) {
            var parsed = QuestLineSet.CODEC.parse(JsonOps.INSTANCE,
                    JsonParser.parseString(entry.getValue()));
            if (parsed.error().isPresent()) {
                report.error("任务线 " + entry.getKey() + " 解析失败：" + parsed.error().get().message());
                continue;
            }
            all.addAll(parsed.result().orElseThrow().quests());
        }
        all.sort(Comparator.comparingInt(QuestLine::phase));
        Map<String, QuestLine> byId = new LinkedHashMap<>();
        List<QuestLine> kept = new ArrayList<>();
        for (QuestLine quest : all) {
            if (byId.putIfAbsent(quest.id(), quest) != null) {
                report.error("任务 id 重复：" + quest.id());
                continue;
            }
            kept.add(quest);
        }
        return new QuestCatalog(kept, byId);
    }

    public List<QuestLine> quests() {
        return quests;
    }

    public Map<String, QuestLine> byId() {
        return byId;
    }

    public Optional<QuestLine> quest(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    public List<QuestLine> available(Map<String, Boolean> completedFlags) {
        return quests.stream()
                .filter(quest -> quest.requires().stream().allMatch(key -> completedFlags.getOrDefault(key, false)))
                .toList();
    }
}
