package com.mornfire.gmld.storystate;

import com.mojang.logging.LogUtils;
import com.mornfire.gmld.Gmld;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

@EventBusSubscriber(modid = Gmld.MOD_ID)
public final class StoryProgressMigration {
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final String STORY_PROGRESS_PATH = "story_progress";

    private static final Legacy PREVIOUS = legacy("gmdlib");
    private static final Legacy ORIGINAL = legacy("sqdclib");

    private static final List<Legacy> LEGACIES = List.of(PREVIOUS, ORIGINAL);

    private static int migratedPlayers;
    private static int migratedFlags;

    private record Legacy(String namespace, DeferredRegister<AttachmentType<?>> types,
                          DeferredHolder<AttachmentType<?>, AttachmentType<StoryProgress>> holder) {}

    private static Legacy legacy(String namespace) {
        DeferredRegister<AttachmentType<?>> types =
                DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, namespace);
        DeferredHolder<AttachmentType<?>, AttachmentType<StoryProgress>> holder =
                types.register(STORY_PROGRESS_PATH, () -> AttachmentType
                        .serializable(owner -> new StoryProgress(owner instanceof Player player ? player : null))
                        .build());
        return new Legacy(namespace, types, holder);
    }

    public static void registerLegacyTypes(IEventBus modEventBus) {
        for (Legacy legacy : LEGACIES) {
            legacy.types().register(modEventBus);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            migrate(player);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        if (migratedPlayers > 0) {
            LOGGER.info("[gmld] 旧存档剧情进度迁移汇总：{} 个玩家、{} 条旗标", migratedPlayers, migratedFlags);
        }
        migratedPlayers = 0;
        migratedFlags = 0;
    }

    private static void migrate(ServerPlayer player) {
        StoryProgress current = player.getExistingDataOrNull(Gmld.STORY_PROGRESS);
        if (current != null && !current.isEmpty()) {

            return;
        }
        for (Legacy legacy : LEGACIES) {
            StoryProgress old = player.getExistingDataOrNull(legacy.holder());
            if (old == null) {
                continue;
            }
            if (old.isEmpty()) {

                player.removeData(legacy.holder());
                continue;
            }
            if (current == null) {
                current = player.getData(Gmld.STORY_PROGRESS);
            }
            int flags = old.getFlags().size();
            int counters = old.getCounterKeys().size();
            int quests = old.getCompletedQuests().size() + old.getActiveQuests().size()
                    + old.getFailedQuests().size();
            int strings = old.getStringKeys().size();
            int dialogue = old.getDialogue().isPresent() ? 1 : 0;

            current.copyFrom(old);
            player.syncData(Gmld.STORY_PROGRESS);

            player.removeData(legacy.holder());

            migratedPlayers++;
            migratedFlags += flags;
            LOGGER.info("[gmld] 旧存档剧情进度已迁移（来自 {}:{}）：{}，旗标 {} 条、计数 {} 个、任务 {} 个、字符串 {} 条、对话位置 {}",
                    legacy.namespace(), STORY_PROGRESS_PATH, player.getGameProfile().getName(),
                    flags, counters, quests, strings, dialogue);
            return;
        }
    }

    private StoryProgressMigration() {}
}
