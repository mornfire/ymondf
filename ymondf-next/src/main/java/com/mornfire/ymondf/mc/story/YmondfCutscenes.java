package com.mornfire.ymondf.mc.story;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.mornfire.gmld.cutscene.CutsceneDefinition;
import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.gmld.dialogue.DialogueDefinition;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.ymondf.core.ModId;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class YmondfCutscenes {
    private static final String CUTSCENE_DIR = "story_cutscene";
    private static final String DIALOGUE_DIR = "story_dialogue";
    private static final String LIB = "gmld";
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        registerAll(parse(event.getServer().getResourceManager()));
    }

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener((barrier, manager, prepProfiler, reloadProfiler, background, game) ->
                CompletableFuture.supplyAsync(() -> parse(manager), background)
                        .thenCompose(barrier::wait)
                        .thenAcceptAsync(YmondfCutscenes::registerAll, game));
    }

    private static Snapshot parse(ResourceManager manager) {
        Map<String, CutsceneDefinition> cutscenes = new LinkedHashMap<>();
        for (Map.Entry<String, String> file : read(manager, CUTSCENE_DIR).entrySet()) {
            try {
                DataResult<CutsceneDefinition> parsed = CutsceneDefinition.CODEC.parse(
                        JsonOps.INSTANCE, JsonParser.parseString(file.getValue()));
                if (parsed.result().isPresent()) {
                    cutscenes.put(file.getKey(), parsed.result().get());
                } else {
                    LOG.error("[ymondf] 过场 {} 解析失败：{}", file.getKey(),
                            parsed.error().map(DataResult.Error::message).orElse("?"));
                }
            } catch (RuntimeException error) {
                LOG.error("[ymondf] 过场 {} 读取失败", file.getKey(), error);
            }
        }
        Map<String, DialogueDefinition> dialogues = new LinkedHashMap<>();
        for (Map.Entry<String, String> file : read(manager, DIALOGUE_DIR).entrySet()) {
            try {
                DataResult<DialogueDefinition> parsed = DialogueDefinition.CODEC.parse(
                        JsonOps.INSTANCE, JsonParser.parseString(file.getValue()));
                if (parsed.result().isPresent()) {
                    dialogues.put(file.getKey(), parsed.result().get());
                } else {
                    LOG.error("[ymondf] 对话 {} 解析失败：{}", file.getKey(),
                            parsed.error().map(DataResult.Error::message).orElse("?"));
                }
            } catch (RuntimeException error) {
                LOG.error("[ymondf] 对话 {} 读取失败", file.getKey(), error);
            }
        }
        return new Snapshot(cutscenes, dialogues);
    }

    private static Map<String, String> read(ResourceManager manager, String directory) {
        Map<String, String> files = new LinkedHashMap<>();
        java.util.List<String> foreign = new java.util.ArrayList<>();
        int foreignCount = 0;
        for (Map.Entry<ResourceLocation, net.minecraft.server.packs.resources.Resource> entry
                : manager.listResources(directory, location -> location.getPath().endsWith(".json")).entrySet()) {
            ResourceLocation location = entry.getKey();
            if (!ModId.MOD_ID.equals(location.getNamespace())) {

                foreignCount++;
                if (foreign.size() < 3) {
                    foreign.add(location.toString());
                }
                continue;
            }
            String path = location.getPath();
            String name = path.substring(path.lastIndexOf('/') + 1,
                    path.length() - ".json".length());
            if (name.startsWith("_")) {
                continue;
            }
            try (java.io.BufferedReader reader = new java.io.BufferedReader(
                    new InputStreamReader(entry.getValue().open(), StandardCharsets.UTF_8))) {
                String previous = files.put(name,
                        reader.lines().reduce("", (left, right) -> left + right + "\n"));
                if (previous != null) {
                    LOG.warn("[ymondf] {} 下多条记录共用文件名 {}，{} 已覆盖", directory, name, location);
                }
            } catch (Exception error) {
                LOG.error("[ymondf] 读取 {} 失败", location, error);
            }
        }
        if (foreignCount > 0) {
            LOG.warn("[ymondf] {} 下有 {} 个非 ymоndf 命名空间的 json 被跳过（{}）",
                    directory, foreignCount, String.join(", ", foreign));
        }
        return files;
    }

    private static Set<ResourceLocation> registeredCutscenes = Set.of();
    private static Set<ResourceLocation> registeredDialogues = Set.of();

    private static void registerAll(Snapshot snapshot) {
        Set<ResourceLocation> cutscenes = new HashSet<>();
        for (Map.Entry<String, CutsceneDefinition> entry : snapshot.cutscenes().entrySet()) {
            for (String namespace : new String[]{ModId.MOD_ID, LIB}) {
                ResourceLocation id = id(namespace, entry.getKey());
                Cutscenes.register(id, entry.getValue());
                cutscenes.add(id);
            }
        }
        for (ResourceLocation stale : registeredCutscenes) {
            if (!cutscenes.contains(stale)) {
                Cutscenes.unregister(stale);
            }
        }
        registeredCutscenes = cutscenes;

        Set<ResourceLocation> dialogues = new HashSet<>();
        for (Map.Entry<String, DialogueDefinition> entry : snapshot.dialogues().entrySet()) {
            for (String namespace : new String[]{ModId.MOD_ID, LIB}) {
                ResourceLocation id = id(namespace, entry.getKey());
                Dialogues.register(id, entry.getValue());
                dialogues.add(id);
            }
        }
        for (ResourceLocation stale : registeredDialogues) {
            if (!dialogues.contains(stale)) {
                Dialogues.unregister(stale);
            }
        }
        registeredDialogues = dialogues;

        LOG.info("[ymondf] 过场/对话代码注册：{} 条过场 / {} 条对话（双命名空间）",
                cutscenes.size(), dialogues.size());
    }

    private static ResourceLocation id(String namespace, String name) {
        return ResourceLocation.fromNamespaceAndPath(namespace, name);
    }

    private record Snapshot(Map<String, CutsceneDefinition> cutscenes,
                            Map<String, DialogueDefinition> dialogues) {
    }

    private YmondfCutscenes() {
    }
}
