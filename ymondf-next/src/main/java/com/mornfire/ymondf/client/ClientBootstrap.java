package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.WindlessSkillFx;
import com.mornfire.ymondf.mc.entity.ModArenaEntities;
import com.mornfire.ymondf.mc.entity.ModEliteEntities;

import com.mornfire.ymondf.mc.entity.ModPreludeEntities;
import com.mornfire.ymondf.mc.entity.ModWindlessEntities;
import com.mornfire.ymondf.mc.net.DossierViewer;
import com.mornfire.ymondf.mc.net.FragmentViewer;
import com.mornfire.ymondf.mc.net.SkillFxView;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

@EventBusSubscriber(modid = ModId.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientBootstrap {

    static final int TITLE = 0xFF2E2A26;
    static final int BODY = 0xFF3A342C;
    static final int LABEL = 0xFF6E6456;
    static final int RULE = 0xFFB8AE9C;
    static final int PAPER_EDGE = 0x30C3A06C;
    static final int SEPARATOR = 0x40000000;
    static final int SHADE = 0x18000000;

    private static boolean installed;

    public static void init() {
        if (installed) {
            return;
        }
        installed = true;
        FragmentViewer.Holder.set(new FragmentViewerImpl());
        DossierViewer.Holder.set(new DossierViewerImpl());
        com.mornfire.ymondf.mc.net.TapeViewer.Holder.set(new com.mornfire.ymondf.client.tape.TapeViewerImpl());
        HudViewsImpl.install();

        SkillFxView.Holder.set(SkillFxRenderer::add);
        WindlessSkillFx.Holder.install(new ClientWindlessFx());

        ClientAudioPrefs.install();
        NightPulseOverlay.install();
        MoonPhaseMusic.install();
        SanityOverlay.install();
        LyricsSync.install();
        WellOverlay.install();
        QuestHud.install();
        TornadoEvents.install();
        MoonPhaseClientEvents.install();
        AdventureMusic.install();
        ClientCutsceneHooks.install();
        WindlessLyrics.install();
        WindlessMusic.install();
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModArenaEntities.MOON.get(), MoonRenderer::new);
        event.registerEntityRenderer(ModArenaEntities.CANNON.get(), MoonCannonRenderer::new);

        event.registerEntityRenderer(ModArenaEntities.AVATAR.get(), MoonAvatarGeoRenderer::new);
        event.registerEntityRenderer(ModArenaEntities.HUSK.get(), MoonHuskGeoRenderer::new);
        event.registerEntityRenderer(ModArenaEntities.SHADE.get(), MoonShadeGeoRenderer::new);
        event.registerEntityRenderer(ModArenaEntities.ALLY.get(), MoonAllyGeoRenderer::new);
        event.registerEntityRenderer(ModEliteEntities.GATEKEEPER.get(), EliteGeoRenderer::new);
        event.registerEntityRenderer(ModEliteEntities.HERALD.get(), EliteGeoRenderer::new);
        event.registerEntityRenderer(ModEliteEntities.NAMER.get(), EliteGeoRenderer::new);
        event.registerEntityRenderer(ModEliteEntities.NAMER_SECOND.get(), EliteGeoRenderer::new);
        event.registerEntityRenderer(com.mornfire.ymondf.mc.entity.ModAcolyteEntities.QI.get(),
                AcolyteGeoRenderer::new);
        event.registerEntityRenderer(com.mornfire.ymondf.mc.entity.ModAcolyteEntities.LU.get(),
                AcolyteGeoRenderer::new);
        event.registerEntityRenderer(com.mornfire.ymondf.mc.entity.ModAcolyteEntities.FENG.get(),
                AcolyteGeoRenderer::new);
        event.registerEntityRenderer(ModArenaEntities.SHELL.get(), ShellGeoRenderer::new);
        event.registerEntityRenderer(ModPreludeEntities.NPC.get(), NpcRenderer::new);
        event.registerEntityRenderer(ModPreludeEntities.PHANTOM_ECHO.get(),
                PhantomEchoRenderer::new);
        event.registerEntityRenderer(ModWindlessEntities.GUST.get(), WindGustRenderer::new);
        event.registerEntityRenderer(ModWindlessEntities.BULLET.get(), WindBulletRenderer::new);
        event.registerEntityRenderer(ModWindlessEntities.FIELD.get(), WindFieldRenderer::new);
        event.registerEntityRenderer(ModWindlessEntities.CORE.get(), WindCoreRenderer::new);
        event.registerEntityRenderer(ModWindlessEntities.TORNADO.get(), WindTornadoRenderer::new);

        event.registerEntityRenderer(ModWindlessEntities.WINDLESS.get(), WindlessGeoRenderer::create);

        event.registerEntityRenderer(ModArenaEntities.AVATAR_FX.get(), AvatarFxRenderer::new);
    }

    @SubscribeEvent
    public static void onRegisterClientExtensions(RegisterClientExtensionsEvent event) {
        ArmorGeoRenderer.register(event);
        GreatswordGeoRenderer.register(event);
        MoonPhaseItemRenderer.register(event);
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "hud"), HudViewsImpl::render);
    }

    private ClientBootstrap() {
    }
}
