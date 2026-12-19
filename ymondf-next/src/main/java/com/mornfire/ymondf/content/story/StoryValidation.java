package com.mornfire.ymondf.content.story;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mornfire.ymondf.content.JsonSource;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StoryValidation {
    public static final String CHAIN_DIR = "story_chain";
    public static final String DIALOGUE_DIR = "story_dialogue";
    public static final String CUTSCENE_DIR = "story_cutscene";

    private static final Set<String> CONDITION_TYPES =
            Set.of("flag", "counter", "sanity", "near", "look", "time", "night", "pages");

    public record Report(List<String> errors, List<String> warnings) {
        public boolean clean() {
            return errors.isEmpty() && warnings.isEmpty();
        }

        public int problems() {
            return errors.size() + warnings.size();
        }

        public String summary() {
            return "错误 " + errors.size() + " 条，警告 " + warnings.size() + " 条";
        }
    }

    public static Report validate(JsonSource source) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        Set<String> cutscenes = source.read(CUTSCENE_DIR).keySet();
        Set<String> dialogues = source.read(DIALOGUE_DIR).keySet();

        Map<String, String> files = source.read(CHAIN_DIR);
        Map<String, String> nodeOwner = new HashMap<>();
        List<ChainFile> chains = new ArrayList<>();
        for (Map.Entry<String, String> file : files.entrySet()) {
            if (file.getKey().startsWith("_")) {
                continue;
            }
            JsonObject root;
            try {
                root = JsonParser.parseString(file.getValue()).getAsJsonObject();
            } catch (RuntimeException exception) {
                warnings.add("链文件 " + file.getKey() + " 不是合法 JSON，跳过校验");
                continue;
            }
            JsonArray nodes = root.has("nodes") ? root.getAsJsonArray("nodes") : new JsonArray();
            chains.add(new ChainFile(file.getKey(), nodes));
            for (JsonElement element : nodes) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject node = element.getAsJsonObject();
                if (!node.has("id")) {
                    errors.add("链 " + file.getKey() + " 有节点缺少 id");
                    continue;
                }
                String id = node.get("id").getAsString();
                String previous = nodeOwner.putIfAbsent(id, file.getKey());
                if (previous != null) {
                    errors.add("节点 id 重复：" + id + "（" + previous + " / " + file.getKey() + "）");
                }
            }
        }

        for (ChainFile chain : chains) {
            for (JsonElement element : chain.nodes()) {
                if (!element.isJsonObject()) {
                    continue;
                }
                JsonObject node = element.getAsJsonObject();
                String id = node.has("id") ? node.get("id").getAsString() : "?";
                checkDependencies(node, id, chain.file(), nodeOwner.keySet(), warnings);
                checkConditions(node, id, chain.file(), errors);
                checkReferences(node, id, chain.file(), cutscenes, dialogues, errors);
            }
        }
        return new Report(List.copyOf(errors), List.copyOf(warnings));
    }

    private static void checkDependencies(JsonObject node, String id, String file,
            Set<String> knownNodes, List<String> warnings) {
        if (!node.has("after")) {
            return;
        }
        for (JsonElement dependency : node.getAsJsonArray("after")) {
            String target = dependency.getAsString();
            if (!knownNodes.contains(target)) {
                warnings.add("链 " + file + " 的节点 " + id + " 前置 " + target
                        + " 不存在，该节点永远不可达");
            }
        }
    }

    private static void checkConditions(JsonObject node, String id, String file,
            List<String> errors) {
        if (!node.has("when")) {
            return;
        }
        for (JsonElement element : node.getAsJsonArray("when")) {
            if (!element.isJsonObject()) {
                errors.add("链 " + file + " 的节点 " + id + " 的 when 里有非对象条件");
                continue;
            }
            JsonObject condition = element.getAsJsonObject();
            String type = condition.has("type") ? condition.get("type").getAsString() : "";
            if (!CONDITION_TYPES.contains(type)) {
                errors.add("链 " + file + " 的节点 " + id + " 用了未知条件类型：" + type);
            }
        }
    }

    private static void checkReferences(JsonObject node, String id, String file,
            Set<String> cutscenes, Set<String> dialogues, List<String> errors) {
        if (!node.has("then")) {
            return;
        }
        for (JsonElement element : node.getAsJsonArray("then")) {
            if (!element.isJsonObject()) {
                continue;
            }
            JsonObject action = element.getAsJsonObject();
            String type = action.has("type") ? action.get("type").getAsString() : "";
            String reference = action.has("id") ? action.get("id").getAsString() : "";
            String plain = plainName(reference);
            if ("cutscene".equals(type) && !cutscenes.contains(plain)) {
                errors.add("链 " + file + " 的节点 " + id + " 引用了不存在的过场 " + reference);
            }
            if ("dialogue".equals(type) && !dialogues.contains(plain)) {
                errors.add("链 " + file + " 的节点 " + id + " 引用了不存在的对话 " + reference);
            }
        }
    }

    private static String plainName(String reference) {
        int colon = reference.indexOf(':');
        return colon < 0 ? reference : reference.substring(colon + 1);
    }

    private record ChainFile(String file, JsonArray nodes) {
    }

    private StoryValidation() {
    }
}
