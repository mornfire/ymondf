package com.mornfire.ymondf.mc;

import com.mornfire.ymondf.content.JsonSource;
import com.mornfire.ymondf.content.LoadReport;
import com.mornfire.ymondf.content.fragment.FragmentCatalog;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.content.quest.QuestObjectives;
import com.mornfire.ymondf.content.story.StoryChainCatalog;
import com.mornfire.ymondf.content.tape.TapeCatalog;
import com.mornfire.ymondf.content.tape.TapeLanguages;
import com.mornfire.ymondf.content.world.MirrorRegionCatalog;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.ServiceRegistry;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.archive.DossierArchive;
import com.mornfire.ymondf.mc.content.ClasspathJsonSource;
import com.mornfire.ymondf.mc.quest.KillEvents;
import com.mornfire.ymondf.mc.quest.QuestTickDriver;
import com.mornfire.ymondf.mc.registry.ModSounds;
import com.mornfire.ymondf.mc.story.StoryTickDriver;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@Mod(ModId.MOD_ID)
public final class YmondfMod {
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);
    private static final ServiceRegistry SERVICES = new ServiceRegistry();

    public YmondfMod(IEventBus modEventBus, ModContainer container) {
        LoadReport report = new LoadReport();
        JsonSource source = new ClasspathJsonSource();
        StoryChainCatalog chains = StoryChainCatalog.load(source, "story_chain", report);
        QuestCatalog quests = QuestCatalog.load(source, "story_quest", report);
        FragmentLibrary fragments = FragmentCatalog.load(source, "fragment", report);
        MirrorRegionCatalog mirror = MirrorRegionCatalog.load(source, report);
        TapeCatalog tapes = TapeCatalog.load(source, "tapes", report);
        for (TapeCatalog.TapeVolume tapeVolume : tapes.volumes()) {
            for (TapeCatalog.TapeLine line : tapeVolume.lines()) {
                for (String language : TapeLanguages.ALL) {
                    ModSounds.registerExtra("tape/" + language + "/" + line.id());
                }
            }
        }
        SERVICES.register(DossierArchive.class, new DossierArchive(fragments));

        SERVICES.register(TickScheduler.class, new TickScheduler())
                .register(StoryChainCatalog.class, chains)
                .register(QuestCatalog.class, quests)
                .register(FragmentLibrary.class, fragments)
                .register(MirrorRegionCatalog.class, mirror)
                .register(TapeCatalog.class, tapes)
                .freeze();

        LOG.info("[ymondf] 内容载入：链 {} 条 / 节点 {} 个，任务 {} 条，残页 {} 篇，{}",
                chains.chains().size(), chains.nodeCount(), quests.quests().size(),
                fragments.total(), report.summary());
        for (String error : report.errors()) {
            LOG.error("[ymondf] {}", error);
        }

        QuestObjectives objectives = QuestObjectives.defaults();
        NeoForge.EVENT_BUS.register(new StoryTickDriver(quests));
        NeoForge.EVENT_BUS.register(new QuestTickDriver(quests, objectives));
        NeoForge.EVENT_BUS.register(new KillEvents(quests, objectives));

        com.mornfire.ymondf.mc.registry.ModDataComponents.COMPONENTS.register(modEventBus);
        com.mornfire.ymondf.mc.registry.ModAttachments.TYPES.register(modEventBus);
        com.mornfire.ymondf.mc.registry.ModItems.ITEMS.register(modEventBus);

        com.mornfire.ymondf.mc.block.ModBlocks.BLOCKS.register(modEventBus);
        com.mornfire.ymondf.mc.block.ModBlocks.ITEMS.register(modEventBus);
        com.mornfire.ymondf.mc.registry.ModCreativeTab.TABS.register(modEventBus);

        com.mornfire.ymondf.mc.registry.ModArmorMaterial.MATERIALS.register(modEventBus);
        com.mornfire.ymondf.mc.effect.ModEffects.EFFECTS.register(modEventBus);

        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON,
                com.mornfire.ymondf.mc.config.YmondfConfig.SPEC);

        com.mornfire.ymondf.mc.registry.ModSounds.SOUNDS.register(modEventBus);
        com.mornfire.ymondf.mc.registry.ModSounds.VerifyResult soundCheck =
                com.mornfire.ymondf.mc.registry.ModSounds.verify();
        if (!soundCheck.clean()) {
            LOG.warn("[ymondf] 声音自检：{} miss={}", soundCheck.summary(), soundCheck.missing());
        }

        com.mornfire.ymondf.mc.entity.ModArenaEntities.ENTITIES.register(modEventBus);
        com.mornfire.ymondf.mc.entity.ModEliteEntities.ENTITIES.register(modEventBus);
        com.mornfire.ymondf.mc.entity.ModAcolyteEntities.ENTITIES.register(modEventBus);
        com.mornfire.ymondf.mc.entity.ModWindlessEntities.ENTITIES.register(modEventBus);
        com.mornfire.ymondf.mc.entity.ModPreludeEntities.ENTITIES.register(modEventBus);
        modEventBus.addListener(com.mornfire.ymondf.mc.entity.ModArenaEntities::registerAttributes);
        modEventBus.addListener(com.mornfire.ymondf.mc.entity.ModEliteEntities::registerAttributes);
        modEventBus.addListener(com.mornfire.ymondf.mc.entity.ModAcolyteEntities::registerAttributes);
        modEventBus.addListener(com.mornfire.ymondf.mc.entity.ModWindlessEntities::registerAttributes);
        modEventBus.addListener(com.mornfire.ymondf.mc.entity.ModPreludeEntities::registerAttributes);
        com.mornfire.ymondf.mc.recipe.ModRecipes.SERIALIZERS.register(modEventBus);

        if (net.neoforged.fml.loading.FMLEnvironment.dist
                == net.neoforged.api.distmarker.Dist.CLIENT) {
            com.mornfire.ymondf.client.ClientBootstrap.init();
        }

        TickScheduler scheduler = SERVICES.get(TickScheduler.class);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) ->
                scheduler.tick());

        modEventBus.addListener(com.mornfire.ymondf.mc.net.ModPayloads::register);

        com.mornfire.ymondf.mc.world.MirrorService.init(scheduler, mirror);
    }

    public static ServiceRegistry services() {
        return SERVICES;
    }
}
