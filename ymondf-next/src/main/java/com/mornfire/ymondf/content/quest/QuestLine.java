package com.mornfire.ymondf.content.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

public record QuestLine(String id, Type type, String title, String objective,
                        List<String> requires, List<String> flags, int phase) {

    public enum Type {
        CINEMATIC("cinematic"), DIALOGUE("dialogue"), FETCH("fetch"), COMBAT("combat");

        private final String key;

        Type(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public static Type byKey(String key) {
            for (Type type : values()) {
                if (type.key.equals(key)) {
                    return type;
                }
            }
            throw new IllegalArgumentException("unknown quest type: " + key);
        }
    }

    private static final Codec<Type> TYPE_CODEC =
            Codec.STRING.comapFlatMap(raw -> {
                try {
                    return com.mojang.serialization.DataResult.success(Type.byKey(raw));
                } catch (IllegalArgumentException error) {
                    return com.mojang.serialization.DataResult.error(error::getMessage);
                }
            }, Type::key);

    public static final Codec<QuestLine> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(QuestLine::id),
            TYPE_CODEC.fieldOf("type").forGetter(QuestLine::type),
            Codec.STRING.fieldOf("title").forGetter(QuestLine::title),
            Codec.STRING.fieldOf("objective").forGetter(QuestLine::objective),
            Codec.STRING.listOf().optionalFieldOf("requires", List.of()).forGetter(QuestLine::requires),
            Codec.STRING.listOf().optionalFieldOf("flags", List.of()).forGetter(QuestLine::flags),
            Codec.INT.optionalFieldOf("phase", 1).forGetter(QuestLine::phase)
    ).apply(instance, QuestLine::new));

    public boolean isDialogue() {
        return type == Type.DIALOGUE;
    }

    public boolean isCombat() {
        return type == Type.COMBAT;
    }
}
