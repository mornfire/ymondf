package com.mornfire.ymondf.content.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

public record QuestLineSet(String id, List<QuestLine> quests) {
    public static final Codec<QuestLineSet> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(QuestLineSet::id),
            QuestLine.CODEC.listOf().optionalFieldOf("quests", List.of()).forGetter(QuestLineSet::quests)
    ).apply(instance, QuestLineSet::new));
}
