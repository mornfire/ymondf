package com.mornfire.ymondf.content.story;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class StoryChainCatalog {
    private final List<StoryChain> chains;
    private final Map<String, StoryNode> nodes;

    private StoryChainCatalog(List<StoryChain> chains, Map<String, StoryNode> nodes) {
        this.chains = List.copyOf(chains);
        this.nodes = Map.copyOf(nodes);
    }

    public static StoryChainCatalog load(JsonSource source, String directory, LoadReport report) {
        List<StoryChain> chains = new ArrayList<>();
        Map<String, StoryNode> nodes = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : source.read(directory).entrySet()) {
            String name = entry.getKey();
            if (name.startsWith("_")) {

                report.warn("跳过下划线开头的链文件：" + name);
                continue;
            }
            var parsed = StoryChain.CODEC.parse(JsonOps.INSTANCE,
                    JsonParser.parseString(entry.getValue()));
            if (parsed.error().isPresent()) {
                report.error("链 " + name + " 解析失败：" + parsed.error().get().message());
                continue;
            }
            StoryChain chain = parsed.result().orElseThrow();
            chains.add(chain);
            for (StoryNode node : chain.nodes()) {
                StoryNode previous = nodes.putIfAbsent(node.id(), node);
                if (previous != null) {
                    report.error("节点 id 重复：" + node.id() + "（链 " + chain.id() + "）");
                }
            }
        }
        return new StoryChainCatalog(chains, nodes);
    }

    public List<StoryChain> chains() {
        return chains;
    }

    public Map<String, StoryNode> nodes() {
        return nodes;
    }

    public Optional<StoryNode> node(String id) {
        return Optional.ofNullable(nodes.get(id));
    }

    public int nodeCount() {
        return nodes.size();
    }
}
