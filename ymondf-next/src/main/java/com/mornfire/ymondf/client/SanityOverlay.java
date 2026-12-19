package com.mornfire.ymondf.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class SanityOverlay {
    private static final ResourceLocation VIGNETTE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/gui/sanity_vignette.png");
    private static final int SANITY_MAX = 100;

    private static final float CURVE = 1.4F;
    private static final int PULSE_TICKS = 80;
    private static final float PULSE_MIN = 0.22F;
    private static final float PULSE_MAX = 0.5F;
    private static final int PULSE_SANITY = 30;
    private static final int EDGE_BASE = 22;
    private static final int EDGE_SPAN = 40;

    private static boolean installed;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(SanityOverlay::onRenderGui);
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            return;
        }
        StoryProgress progress = StoryProgress.of(player);
        int sanity = Mth.clamp(progress.getCounter(ProgressKeys.SANITY), 0, SANITY_MAX);
        GuiGraphics graphics = event.getGuiGraphics();

        if (progress.hasFlag(ProgressKeys.MUTATION)) {
            drawBar(graphics, player, sanity);
        }
        if (sanity >= SANITY_MAX) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        float t = Mth.clamp((SANITY_MAX - sanity) / (float) SANITY_MAX, 0.0F, 1.0F);
        float alpha = (float) Math.pow(t, CURVE);

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        graphics.setColor(1.0F, 1.0F, 1.0F, alpha);
        graphics.blit(VIGNETTE, 0, 0, 0, 0.0F, 0.0F, width, height, width, height);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();

        if (sanity < PULSE_SANITY) {
            drawPulse(graphics, event, width, height, t);
        }
    }

    private static void drawBar(GuiGraphics graphics, LocalPlayer player, int sanity) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int left = width / 2 - 91;
        int rowOffset = 39 + (player.getArmorValue() > 0 ? 10 : 0);
        int barWidth = 81;
        int barHeight = 3;
        int top = height - rowOffset - 7;

        graphics.fill(left - 1, top - 1, left + barWidth + 1, top + barHeight + 1, 0xB0000000);
        graphics.fill(left, top, left + barWidth, top + barHeight, 0x90101014);

        float ratio = Mth.clamp(sanity / (float) SANITY_MAX, 0.0F, 1.0F);
        int filled = Math.round(barWidth * ratio);
        if (filled > 0) {
            graphics.fill(left, top, left + filled, top + barHeight, barColor(ratio));
        }
    }

    private static int barColor(float ratio) {
        int red = Math.round(Mth.lerp(ratio, 0xB3, 0x9A));
        int green = Math.round(Mth.lerp(ratio, 0x22, 0x7B));
        int blue = Math.round(Mth.lerp(ratio, 0x3A, 0xD0));
        return 0xF0000000 | red << 16 | green << 8 | blue;
    }

    private static void drawPulse(GuiGraphics graphics, RenderGuiEvent.Post event, int width,
                                  int height, float t) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float ticks = Minecraft.getInstance().player.tickCount + partial;
        float wave = 0.5F + 0.5F * Mth.sin(ticks / PULSE_TICKS * Mth.TWO_PI);
        float alpha = Mth.lerp(wave, PULSE_MIN, PULSE_MAX) * t;
        int color = Mth.clamp((int) (alpha * 255.0F), 0, 255) << 24;
        int band = EDGE_BASE + (int) (EDGE_SPAN * t);
        graphics.fill(0, 0, width, band, color);
        graphics.fill(0, height - band, width, height, color);
        graphics.fill(0, 0, band, height, color);
        graphics.fill(width - band, 0, width, height, color);
    }

    private SanityOverlay() {
    }
}
