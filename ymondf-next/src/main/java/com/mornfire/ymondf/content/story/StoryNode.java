package com.mornfire.ymondf.content.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

public record StoryNode(String id, List<String> after, List<StoryCondition> when,
                        List<StoryAction> then) {

    public static final Codec<StoryNode> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(StoryNode::id),
            Codec.STRING.listOf().optionalFieldOf("after", List.of()).forGetter(StoryNode::after),
            StoryCondition.CODEC.listOf().optionalFieldOf("when", List.of()).forGetter(StoryNode::when),
            StoryAction.CODEC.listOf().optionalFieldOf("then", List.of()).forGetter(StoryNode::then)
    ).apply(instance, StoryNode::new));

    public boolean canRun(StoryContext context) {
        for (StoryCondition condition : when) {
            if (!condition.test(context)) {
                return false;
            }
        }
        return true;
    }

    public void run(StoryContext context, ActionSink sink) {
        StoryAction.runAll(then, context, sink);
    }

    public boolean dependsOn(String otherId) {
        return after.contains(otherId);
    }
}
