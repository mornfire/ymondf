package com.mornfire.ymondf.content.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

public sealed interface StoryAction {

    Codec<StoryAction> CODEC = Codec.STRING.partialDispatch("type",
            action -> DataResult.success(action.type()),
            name -> switch (name) {
                case "cutscene" -> DataResult.success(Cutscene.CODEC);
                case "dialogue" -> DataResult.success(Dialogue.CODEC);
                case "flag" -> DataResult.success(Flag.CODEC);
                case "quest" -> DataResult.success(Quest.CODEC);
                case "counter" -> DataResult.success(Counter.CODEC);
                case "sound" -> DataResult.success(Sound.CODEC);
                case "map" -> DataResult.success(MapGift.CODEC);
                case "message" -> DataResult.success(Message.CODEC);
                case "branch" -> DataResult.success(Branch.CODEC);
                default -> DataResult.error(() -> "unknown action type: " + name);
            });

    void run(StoryContext context, ActionSink sink);

    String type();

    static String id(String raw) {
        return raw.indexOf(':') >= 0 ? raw : "ymondf:" + raw;
    }

    static void runAll(List<StoryAction> actions, StoryContext context, ActionSink sink) {
        for (StoryAction action : actions) {
            action.run(context, sink);
        }
    }

    record Cutscene(String id) implements StoryAction {
        public static final MapCodec<Cutscene> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Cutscene::id)
        ).apply(instance, raw -> new Cutscene(StoryAction.id(raw))));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.playCutscene(id);
        }

        @Override
        public String type() {
            return "cutscene";
        }
    }

    record Dialogue(String id) implements StoryAction {
        public static final MapCodec<Dialogue> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Dialogue::id)
        ).apply(instance, raw -> new Dialogue(StoryAction.id(raw))));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.startDialogue(id);
        }

        @Override
        public String type() {
            return "dialogue";
        }
    }

    record Flag(String key, boolean value) implements StoryAction {
        public static final MapCodec<Flag> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("key").forGetter(Flag::key),
                Codec.BOOL.optionalFieldOf("value", true).forGetter(Flag::value)
        ).apply(instance, Flag::new));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.setFlag(key, value);
        }

        @Override
        public String type() {
            return "flag";
        }
    }

    record Quest(String questId) implements StoryAction {
        public static final MapCodec<Quest> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("id").forGetter(Quest::questId)
        ).apply(instance, Quest::new));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.completeQuest(questId);
        }

        @Override
        public String type() {
            return "quest";
        }
    }

    record Counter(String key, int amount, boolean absolute) implements StoryAction {
        public static final MapCodec<Counter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("key").forGetter(Counter::key),
                Codec.INT.optionalFieldOf("amount", 1).forGetter(Counter::amount),
                Codec.BOOL.optionalFieldOf("absolute", false).forGetter(Counter::absolute)
        ).apply(instance, Counter::new));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            if (absolute) {
                sink.setCounter(key, amount);
            } else {
                sink.addCounter(key, amount);
            }
        }

        @Override
        public String type() {
            return "counter";
        }
    }

    record Sound(String sound, float volume, float pitch, boolean personal) implements StoryAction {
        public static final MapCodec<Sound> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("sound").forGetter(Sound::sound),
                Codec.FLOAT.optionalFieldOf("volume", 0.7F).forGetter(Sound::volume),
                Codec.FLOAT.optionalFieldOf("pitch", 1.0F).forGetter(Sound::pitch),
                Codec.BOOL.optionalFieldOf("notify", false).forGetter(Sound::personal)
        ).apply(instance, (raw, volume, pitch, personal) ->
                new Sound(StoryAction.id(raw), volume, pitch, personal)));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.playSound(sound, volume, pitch, personal);
        }

        @Override
        public String type() {
            return "sound";
        }
    }

    record MapGift(double x, double z, int scale) implements StoryAction {
        public static final MapCodec<MapGift> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.DOUBLE.fieldOf("x").forGetter(MapGift::x),
                Codec.DOUBLE.fieldOf("z").forGetter(MapGift::z),
                Codec.INT.optionalFieldOf("scale", 1).forGetter(MapGift::scale)
        ).apply(instance, MapGift::new));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.giveMap(x, z, Math.clamp(scale, 0, 4));
        }

        @Override
        public String type() {
            return "map";
        }
    }

    record Message(String key) implements StoryAction {
        public static final MapCodec<Message> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("key").forGetter(Message::key)
        ).apply(instance, Message::new));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            sink.message(key);
        }

        @Override
        public String type() {
            return "message";
        }
    }

    record Branch(StoryCondition condition, List<StoryAction> whenTrue, List<StoryAction> whenFalse)
            implements StoryAction {
        public static final MapCodec<Branch> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                StoryCondition.CODEC.fieldOf("condition").forGetter(Branch::condition),
                Codec.list(StoryAction.CODEC).optionalFieldOf("then", List.of()).forGetter(Branch::whenTrue),
                Codec.list(StoryAction.CODEC).optionalFieldOf("else", List.of()).forGetter(Branch::whenFalse)
        ).apply(instance, Branch::new));

        @Override
        public void run(StoryContext context, ActionSink sink) {
            runAll(condition.test(context) ? whenTrue : whenFalse, context, sink);
        }

        @Override
        public String type() {
            return "branch";
        }
    }
}
