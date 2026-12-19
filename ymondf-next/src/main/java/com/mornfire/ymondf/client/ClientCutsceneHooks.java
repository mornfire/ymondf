package com.mornfire.ymondf.client;

import com.mornfire.gmld.cutscene.client.ClientCutscenes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class ClientCutsceneHooks {
    private static boolean installed;

    private static Boolean savedHideGui;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(ClientCutsceneHooks::onRenderHand);
        NeoForge.EVENT_BUS.addListener(ClientCutsceneHooks::onClientTick);
        NeoForge.EVENT_BUS.addListener(ClientCutsceneHooks::onRenderGui);
        NeoForge.EVENT_BUS.addListener(ClientCutsceneHooks::onLoggingOut);
    }

    public static void onRenderHand(RenderHandEvent event) {
        if (ClientCutscenes.isPlaying()) {
            event.setCanceled(true);
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean playing = ClientCutscenes.isPlaying();
        if (playing && savedHideGui == null) {
            savedHideGui = minecraft.options.hideGui;
            minecraft.options.hideGui = true;
        } else if (!playing && savedHideGui != null) {
            minecraft.options.hideGui = savedHideGui;
            savedHideGui = null;
        }
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        if (!ClientCutscenes.isPlaying()) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int bar = Math.max(12, height / 9);
        graphics.fill(0, 0, width, bar, 0xFF000000);
        graphics.fill(0, height - bar, width, height, 0xFF000000);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        if (savedHideGui != null) {
            Minecraft.getInstance().options.hideGui = savedHideGui;
            savedHideGui = null;
        }
    }

    private ClientCutsceneHooks() {
    }
}
