package com.mornfire.ymondf.mc.fragment;

import com.google.gson.JsonParser;
import com.mornfire.ymondf.content.LoadReport;
import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentCatalog;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.content.ResourceManagerJsonSource;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class FragmentReloadListener {
    private static final String DIRECTORY = "fragment";
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener((barrier, manager, prepProfiler, reloadProfiler, background, game) ->
                CompletableFuture.supplyAsync(() -> snapshot(manager), background)
                        .thenCompose(barrier::wait)
                        .thenAcceptAsync(FragmentReloadListener::install, game));
    }

    private static Snapshot snapshot(ResourceManager manager) {
        LoadReport report = new LoadReport();
        Map<String, String> files = new ResourceManagerJsonSource(manager).read(DIRECTORY);
        Map<String, String> valid = new LinkedHashMap<>();
        for (Map.Entry<String, String> file : files.entrySet()) {
            try {
                JsonParser.parseString(file.getValue()).getAsJsonObject();
                valid.put(file.getKey(), file.getValue());
            } catch (RuntimeException error) {
                report.error("残页文件 " + file.getKey() + " 不是合法 JSON，已跳过：" + error.getMessage());
            }
        }

        FragmentLibrary fresh = FragmentCatalog.load(directory -> valid, DIRECTORY, report);
        Map<Integer, FragmentArticle> articles = new LinkedHashMap<>();
        for (FragmentArticle article : fresh.all()) {
            articles.put(article.number(), article);
        }
        return new Snapshot(articles, report, files.size());
    }

    private static void install(Snapshot snapshot) {
        FragmentLibrary library = YmondfMod.services().find(FragmentLibrary.class).orElse(null);
        if (library == null) {
            return;
        }
        if (snapshot.articles().isEmpty() && snapshot.files() > 0) {

            LOG.error("[ymondf] 残页重载没有任何可用条目（{} 个文件），保留旧目录", snapshot.files());
        } else {
            library.replace(snapshot.articles());
            LOG.info("[ymondf] 残页目录已重载：{} 篇（{} 个文件）", snapshot.articles().size(),
                    snapshot.files());
        }
        for (String error : snapshot.report().errors()) {
            LOG.error("[ymondf] 残页加载：{}", error);
        }
        for (String warning : snapshot.report().warnings()) {
            LOG.warn("[ymondf] 残页加载：{}", warning);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        FragmentLibrary library = YmondfMod.services().find(FragmentLibrary.class).orElse(null);
        if (library != null) {
            library.replace(Map.of());
        }
    }

    private record Snapshot(Map<Integer, FragmentArticle> articles, LoadReport report, int files) {
    }

    private FragmentReloadListener() {
    }
}
