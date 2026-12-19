package com.mornfire.ymondf.content.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record StoryChain(String id, List<StoryNode> nodes) {
    public static final Codec<StoryChain> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("id").forGetter(StoryChain::id),
            StoryNode.CODEC.listOf().optionalFieldOf("nodes", List.of()).forGetter(StoryChain::nodes)
    ).apply(instance, StoryChain::new));

    public Map<String, StoryNode> byId() {
        Map<String, StoryNode> map = new LinkedHashMap<>();
        for (StoryNode node : nodes) {
            map.putIfAbsent(node.id(), node);
        }
        return map;
    }

    public Optional<StoryNode> node(String nodeId) {
        return Optional.ofNullable(byId().get(nodeId));
    }
}
