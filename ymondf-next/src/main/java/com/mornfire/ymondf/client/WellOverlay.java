package com.mornfire.ymondf.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class WellOverlay {
    private static final int WELL_X = 420;
    private static final int WELL_Z = -380;
    private static final double RADIUS = 9.0D;
    private static final float LOOK_DOWN = 25.0F;
    private static final float FADE_STEP = 0.12F;

    private static boolean installed;
    private static boolean active;
    private static float fade;
    private static float previousFade;
    private static float phase;
    private static int ticks;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(WellOverlay::onClientTick);
        NeoForge.EVENT_BUS.addListener(WellOverlay::onRender);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            reset();
            return;
        }
        double dx = player.getX() - WELL_X;
        double dz = player.getZ() - WELL_Z;
        boolean nearWell = dx * dx + dz * dz <= RADIUS * RADIUS;
        boolean lookingDown = player.getXRot() > LOOK_DOWN;
        boolean underground = player.getY() < player.level().getSeaLevel() - 40;
        active = nearWell && lookingDown && !underground;

        previousFade = fade;
        float target = active ? 1.0F : 0.0F;
        if (fade < target) {
            fade = Math.min(target, fade + FADE_STEP);
        } else if (fade > target) {
            fade = Math.max(target, fade - FADE_STEP);
        }
        phase += 0.085F;
        if (phase >= Mth.TWO_PI) {
            phase -= Mth.TWO_PI;
        }
        ticks++;
    }

    public static void onRender(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float strength = Mth.clamp(previousFade + (fade - previousFade) * partial, 0.0F, 1.0F);
        if (strength <= 0.004F) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int water = ((int) (strength * 90.0F) << 24) | 0x0A1626;
        graphics.fill(0, 0, width, height, water);

        int cx = width / 2;
        int cy = (int) (height * 0.62F);
        int radius = (int) (Math.min(width, height) * 0.18F * strength);
        drawMoon(graphics, cx, cy, radius, strength);
        drawRipples(graphics, cx, cy, radius, strength);
    }

    private static void drawMoon(GuiGraphics graphics, int cx, int cy, int radius,
                                 float strength) {
        int core = ((int) (strength * 210.0F) << 24) | 0xD8E8FF;
        int edge = ((int) (strength * 70.0F) << 24) | 0x80BCEC;
        for (int dy = -radius; dy <= radius; dy += 2) {
            int half = (int) Math.sqrt((double) radius * radius - (double) dy * dy);
            int color = Math.abs(dy) > radius * 0.72F ? edge : core;
            graphics.fill(cx - half, cy + dy, cx + half, cy + dy + 2, color);
        }
    }

    private static void drawRipples(GuiGraphics graphics, int cx, int cy, int radius,
                                    float strength) {
        int color = ((int) (strength * 60.0F) << 24) | 0xA0C0FF;
        for (int ring = 0; ring < 3; ring++) {
            float wobble = 1.0F + ring * 0.42F + Mth.sin(phase + ring) * 0.03F;
            float rx = radius * wobble;
            float ry = rx * 0.28F;
            for (int step = 0; step < 48; step++) {
                double angle = Math.PI * 2.0D * step / 48.0D;
                int x = (int) (cx + Math.cos(angle) * rx);
                int y = (int) (cy + Math.sin(angle) * ry);
                graphics.fill(x, y, x + 2, y + 1, color);
            }
        }
    }

    private static void reset() {
        active = false;
        fade = 0.0F;
        previousFade = 0.0F;
        phase = 0.0F;
        ticks = 0;
    }

    private WellOverlay() {
    }
}
