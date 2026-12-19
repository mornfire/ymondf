package com.mornfire.gmld;

import com.mojang.logging.LogUtils;
import com.mornfire.gmld.cutscene.CutsceneDefinition;
import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.gmld.cutscene.net.CutsceneSeekPayload;
import com.mornfire.gmld.cutscene.net.CutsceneSkipPayload;
import com.mornfire.gmld.cutscene.net.CutsceneStartPayload;
import com.mornfire.gmld.cutscene.net.CutsceneStopPayload;
import com.mornfire.gmld.cutscene.net.PlayVideoPayload;
import com.mornfire.gmld.cutscene.net.QteResultPayload;
import com.mornfire.gmld.cutscene.net.QteStartPayload;
import com.mornfire.gmld.cutscene.net.StandInPayload;
import com.mornfire.gmld.cutscene.net.VideoFinishedPayload;
import com.mornfire.gmld.dialogue.DialogueDefinition;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.gmld.dialogue.net.DialogueClosePayload;
import com.mornfire.gmld.dialogue.net.DialogueOpenPayload;
import com.mornfire.gmld.dialogue.net.DialogueSelectPayload;
import com.mornfire.gmld.dialogue.net.DialogueSubmitPayload;
import com.mornfire.gmld.music.net.MusicStartPayload;
import com.mornfire.gmld.music.net.MusicStopPayload;
import com.mornfire.gmld.quest.QuestDefinition;
import com.mornfire.gmld.quest.Quests;
import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.gmld.storystate.StoryProgressMigration;
import com.mornfire.gmld.storystate.action.StoryBridge;
import com.mornfire.gmld.storystate.net.WorldStatePayload;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.slf4j.Logger;

@Mod(Gmld.MOD_ID)
public final class Gmld {
    public static final String MOD_ID = "gmld";
    public static final String NETWORK_VERSION = "7";

    private static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MOD_ID);

    public static final DeferredHolder<AttachmentType<?>, AttachmentType<StoryProgress>> STORY_PROGRESS =
            ATTACHMENT_TYPES.register("story_progress", () -> AttachmentType
                    .serializable(holder -> new StoryProgress(holder instanceof Player player ? player : null))
                    .copyOnDeath()
                    .sync(StoryProgress.SYNC_HANDLER)
                    .build());

    public Gmld(IEventBus modEventBus, ModContainer modContainer) {
        ATTACHMENT_TYPES.register(modEventBus);
        StoryProgressMigration.registerLegacyTypes(modEventBus);
        modEventBus.addListener(this::registerPayloads);
        modEventBus.addListener(this::registerDataPackRegistries);

        StoryBridge.questStarter(Quests::start);
        StoryBridge.questCompleter(Quests::complete);
        StoryBridge.dialogueStarter(Dialogues::start);
        StoryBridge.cutsceneStarter(Cutscenes::play);
        LOGGER.info("[gmld] {} loaded; dialogue advance = SPACE / ENTER / left click",
                NETWORK_VERSION);
    }

    private void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(NETWORK_VERSION);
        registrar.playToClient(WorldStatePayload.TYPE, WorldStatePayload.STREAM_CODEC, WorldStatePayload::handle);
        registrar.playToClient(DialogueOpenPayload.TYPE, DialogueOpenPayload.STREAM_CODEC,
                DialogueOpenPayload::handle);
        registrar.playToClient(DialogueClosePayload.TYPE, DialogueClosePayload.STREAM_CODEC,
                DialogueClosePayload::handle);
        registrar.playToServer(DialogueSelectPayload.TYPE, DialogueSelectPayload.STREAM_CODEC,
                DialogueSelectPayload::handle);
        registrar.playToServer(com.mornfire.gmld.dialogue.net.DialogueAdvancePayload.TYPE,
                com.mornfire.gmld.dialogue.net.DialogueAdvancePayload.STREAM_CODEC,
                com.mornfire.gmld.dialogue.net.DialogueAdvancePayload::handle);
        registrar.playToServer(DialogueSubmitPayload.TYPE, DialogueSubmitPayload.STREAM_CODEC,
                DialogueSubmitPayload::handle);
        registrar.playToClient(CutsceneStartPayload.TYPE, CutsceneStartPayload.STREAM_CODEC,
                CutsceneStartPayload::handle);
        registrar.playToClient(CutsceneStopPayload.TYPE, CutsceneStopPayload.STREAM_CODEC,
                CutsceneStopPayload::handle);
        registrar.playToClient(CutsceneSeekPayload.TYPE, CutsceneSeekPayload.STREAM_CODEC,
                CutsceneSeekPayload::handle);
        registrar.playToServer(CutsceneSkipPayload.TYPE, CutsceneSkipPayload.STREAM_CODEC,
                CutsceneSkipPayload::handle);
        registrar.playToClient(QteStartPayload.TYPE, QteStartPayload.STREAM_CODEC, QteStartPayload::handle);
        registrar.playToServer(QteResultPayload.TYPE, QteResultPayload.STREAM_CODEC, QteResultPayload::handle);
        registrar.playToClient(StandInPayload.TYPE, StandInPayload.STREAM_CODEC, StandInPayload::handle);
        registrar.playToClient(MusicStartPayload.TYPE, MusicStartPayload.STREAM_CODEC, MusicStartPayload::handle);
        registrar.playToClient(MusicStopPayload.TYPE, MusicStopPayload.STREAM_CODEC, MusicStopPayload::handle);
        registrar.playToClient(PlayVideoPayload.TYPE, PlayVideoPayload.STREAM_CODEC, PlayVideoPayload::handle);
        registrar.playToServer(VideoFinishedPayload.TYPE, VideoFinishedPayload.STREAM_CODEC,
                VideoFinishedPayload::handle);
    }

    private void registerDataPackRegistries(DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(Quests.REGISTRY_KEY, QuestDefinition.CODEC, QuestDefinition.CODEC);
        event.dataPackRegistry(Dialogues.REGISTRY_KEY, DialogueDefinition.CODEC, DialogueDefinition.CODEC);
        event.dataPackRegistry(Cutscenes.REGISTRY_KEY, CutsceneDefinition.CODEC, CutsceneDefinition.CODEC);
        LOGGER.info("[gmld] datapack registries registered: {} {} {}",
                Quests.REGISTRY_KEY.location(),
                Dialogues.REGISTRY_KEY.location(),
                Cutscenes.REGISTRY_KEY.location());
    }
}
