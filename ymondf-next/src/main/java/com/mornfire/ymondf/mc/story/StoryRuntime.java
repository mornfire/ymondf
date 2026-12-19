package com.mornfire.ymondf.mc.story;

import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import com.mornfire.ymondf.content.story.StoryChainCatalog;
import com.mornfire.ymondf.content.story.StoryValidation;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.content.ResourceManagerJsonSource;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class StoryRuntime {
    private static final String DIRECTORY = "story_chain";
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);
    private static final JsonSource EMPTY_SOURCE = directory -> Map.of();

    private static final StoryChainCatalog EMPTY = StoryChainCatalog.load(EMPTY_SOURCE, DIRECTORY,
            new LoadReport());

    private static volatile StoryChainCatalog current = EMPTY;

    public static StoryChainCatalog current() {
        return current;
    }

    @SubscribeEvent
    public static void onServerStarted(ServerStartedEvent event) {
        install(snapshot(new ResourceManagerJsonSource(event.getServer().getResourceManager())));
    }

    @SubscribeEvent
    public static void onAddReloadListener(AddReloadListenerEvent event) {
        event.addListener((barrier, manager, prepProfiler, reloadProfiler, background, game) ->
                CompletableFuture.supplyAsync(
                                () -> snapshot(new ResourceManagerJsonSource(manager)), background)
                        .thenCompose(barrier::wait)
                        .thenAcceptAsync(StoryRuntime::install, game));
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        current = EMPTY;
    }

    private static Snapshot snapshot(JsonSource source) {
        LoadReport load = new LoadReport();
        StoryChainCatalog catalog = StoryChainCatalog.load(source, DIRECTORY, load);
        return new Snapshot(catalog, load, StoryValidation.validate(source));
    }

    private static void install(Snapshot snapshot) {
        current = snapshot.catalog();
        LOG.info("[story] 目录已替换：{} 条链 / {} 个节点；加载 {}，校验 {}",
                snapshot.catalog().chains().size(), snapshot.catalog().nodeCount(),
                snapshot.load().summary(), snapshot.validation().summary());
        for (String error : snapshot.load().errors()) {
            LOG.error("[story] 加载：{}", error);
        }
        for (String warning : snapshot.load().warnings()) {
            LOG.warn("[story] 加载：{}", warning);
        }
        for (String error : snapshot.validation().errors()) {
            LOG.error("[story] 校验：{}", error);
        }
        for (String warning : snapshot.validation().warnings()) {
            LOG.warn("[story] 校验：{}", warning);
        }
    }

    private record Snapshot(StoryChainCatalog catalog, LoadReport load,
                            StoryValidation.Report validation) {
    }

    private StoryRuntime() {
    }
}
