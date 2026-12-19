package com.mornfire.ymondf.content.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;

public sealed interface StoryCondition {

    Codec<StoryCondition> CODEC = Codec.STRING.partialDispatch("type",
            condition -> DataResult.success(condition.type()),
            name -> switch (name) {
                case "flag" -> DataResult.success(Flag.CODEC);
                case "counter" -> DataResult.success(Counter.CODEC);
                case "sanity" -> DataResult.success(Sanity.CODEC);
                case "near" -> DataResult.success(Near.CODEC);
                case "look" -> DataResult.success(Look.CODEC);
                case "time" -> DataResult.success(Time.CODEC);
                case "night" -> DataResult.success(Night.CODEC);
                case "pages" -> DataResult.success(Pages.CODEC);
                default -> DataResult.error(() -> "unknown condition type: " + name);
            });

    boolean test(StoryContext context);

    String type();

    record Flag(String key, boolean expected) implements StoryCondition {
        public static final MapCodec<Flag> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("key").forGetter(Flag::key),
                Codec.BOOL.optionalFieldOf("value", true).forGetter(Flag::expected)
        ).apply(instance, Flag::new));

        @Override
        public boolean test(StoryContext context) {
            return context.hasFlag(key) == expected;
        }

        @Override
        public String type() {
            return "flag";
        }
    }

    record Counter(String key, int min, int max) implements StoryCondition {
        public static final MapCodec<Counter> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.fieldOf("key").forGetter(Counter::key),
                Codec.INT.optionalFieldOf("min", Integer.MIN_VALUE).forGetter(Counter::min),
                Codec.INT.optionalFieldOf("max", Integer.MAX_VALUE).forGetter(Counter::max)
        ).apply(instance, Counter::new));

        @Override
        public boolean test(StoryContext context) {
            int value = context.counter(key);
            return value >= min && value <= max;
        }

        @Override
        public String type() {
            return "counter";
        }
    }

    record Sanity(int min, int max) implements StoryCondition {
        public static final MapCodec<Sanity> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.optionalFieldOf("min", 0).forGetter(Sanity::min),
                Codec.INT.optionalFieldOf("max", 100).forGetter(Sanity::max)
        ).apply(instance, Sanity::new));

        @Override
        public boolean test(StoryContext context) {
            int sanity = context.sanity();
            return sanity >= min && sanity <= max;
        }

        @Override
        public String type() {
            return "sanity";
        }
    }

    record Near(Optional<String> site, double x, double z, double radius) implements StoryCondition {
        public static final MapCodec<Near> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("site").forGetter(Near::site),
                Codec.DOUBLE.optionalFieldOf("x", 0.0D).forGetter(Near::x),
                Codec.DOUBLE.optionalFieldOf("z", 0.0D).forGetter(Near::z),
                Codec.DOUBLE.optionalFieldOf("radius", 16.0D).forGetter(Near::radius)
        ).apply(instance, Near::new));

        @Override
        public boolean test(StoryContext context) {
            double targetX = x;
            double targetZ = z;
            if (site.isPresent()) {
                StoryContext.Pos at = context.site(site.get());
                targetX = at.x();
                targetZ = at.z();
            }
            StoryContext.Pos here = context.position();
            double dx = here.x() - targetX;
            double dz = here.z() - targetZ;
            return dx * dx + dz * dz <= radius * radius;
        }

        @Override
        public String type() {
            return "near";
        }
    }

    record Look(double minPitch) implements StoryCondition {
        public static final MapCodec<Look> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.DOUBLE.optionalFieldOf("minPitch", 25.0D).forGetter(Look::minPitch)
        ).apply(instance, Look::new));

        @Override
        public boolean test(StoryContext context) {
            return context.pitch() > minPitch;
        }

        @Override
        public String type() {
            return "look";
        }
    }

    record Time(long min, long max) implements StoryCondition {
        public static final MapCodec<Time> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.LONG.fieldOf("min").forGetter(Time::min),
                Codec.LONG.fieldOf("max").forGetter(Time::max)
        ).apply(instance, Time::new));

        @Override
        public boolean test(StoryContext context) {
            long time = context.dayTime() % 24000L;
            if (min <= max) {
                return time >= min && time <= max;
            }

            return time >= min || time <= max;
        }

        @Override
        public String type() {
            return "time";
        }
    }

    record Night(boolean night) implements StoryCondition {
        public static final MapCodec<Night> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.BOOL.optionalFieldOf("value", true).forGetter(Night::night)
        ).apply(instance, Night::new));

        @Override
        public boolean test(StoryContext context) {
            return context.night() == night;
        }

        @Override
        public String type() {
            return "night";
        }
    }

    record Pages(int count) implements StoryCondition {
        public static final MapCodec<Pages> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.INT.optionalFieldOf("count", 5).forGetter(Pages::count)
        ).apply(instance, Pages::new));

        @Override
        public boolean test(StoryContext context) {

            return context.collectedPages() >= count;
        }

        @Override
        public String type() {
            return "pages";
        }
    }
}
