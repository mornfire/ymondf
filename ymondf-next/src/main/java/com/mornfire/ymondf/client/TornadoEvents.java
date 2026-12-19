package com.mornfire.ymondf.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mornfire.ymondf.core.ModId;
import java.io.IOException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class TornadoEvents {
    private static final Logger LOGGER = LoggerFactory.getLogger(ModId.MOD_ID);
    private static boolean installed;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(TornadoEvents::onRenderLevel);
        NeoForge.EVENT_BUS.addListener(TornadoEvents::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(TornadoEvents::onDimensionChange);
    }

    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }

        int depthTextureId = minecraft.getMainRenderTarget() == null
                ? 0 : minecraft.getMainRenderTarget().getDepthTextureId();
        TornadoFx.renderAll(event, TornadoFx.tornadoShader(), TornadoFx.upsampleShader(),
                depthTextureId);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        TornadoFx.resetOnLogout();
    }

    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        TornadoFx.resetOnLogout();
    }

    @EventBusSubscriber(modid = ModId.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent
        public static void registerShaders(RegisterShadersEvent event) {
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "tornado"),
                                DefaultVertexFormat.POSITION),
                        TornadoFx::setTornadoShader);
            } catch (IOException exception) {
                LOGGER.error("[ymondf] failed to load tornado shader", exception);
            }
            try {
                event.registerShader(new ShaderInstance(event.getResourceProvider(),
                                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                                        "tornado_upsample"),
                                DefaultVertexFormat.POSITION),
                        TornadoFx::setUpsampleShader);
            } catch (IOException exception) {
                LOGGER.error("[ymondf] failed to load tornado upsample shader", exception);
            }
        }

        private Registration() {
        }
    }

    private TornadoEvents() {
    }
}
