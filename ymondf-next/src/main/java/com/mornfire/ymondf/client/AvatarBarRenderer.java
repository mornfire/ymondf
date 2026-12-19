package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class AvatarBarRenderer {
    private static final int WIDTH = 236;
    private static final int BAR_Y = 24;
    private static final int BAR_H = 9;
    private static final int LABEL_COLOR = 0xFFEDE8F5;

    private static final int PHASES = 4;
    private static final int SHADOW_PAD_X = 8;
    private static final int SHADOW_PAD_TOP = 2;
    private static final int SHADOW_PAD_BOTTOM = 5;
    private static final int SHADOW_COLOR = 0x4A000000;
    private static final int INCREMENT = BAR_Y + BAR_H + SHADOW_PAD_BOTTOM;

    private static final int LABEL_DY = 2;
    private static final int PIP_Y = 12;
    private static final int TRACK_BORDER = 1;
    private static final int FILL_HI_H = 3;
    private static final int FILL_LO_H = 2;
    private static final int TICK_COLOR = 0x55000000;
    private static final int OUTLINE_TOP = 0x66000000;
    private static final int OUTLINE_BOTTOM = 0x88000000;
    private static final int TRACK_BG = 0xFF0D0B14;
    private static final int TRACK_INNER = 0xFF171320;

    private static final int BAND_LEN = 46;
    private static final int BAND_PERIOD = 90;
    private static final int BAND_COLOR = 0x22FFFFFF;
    private static final int EDGE_W = 2;

    private static final int[][] COLORS = {
            {0xFF2E3A6E, 0xFF4C5FA8, 0xFF9FB4FF},
            {0xFF4A3A78, 0xFF7A5FB8, 0xFFC9B4FF},
            {0xFFB9B2C6, 0xFFE6E1F0, 0xFFFFFFFF},
            {0xFF6B2A3A, 0xFFA84860, 0xFFFF9FB0},
    };

    private static final FormattedCharSequence[] PHASE_LABELS =
            new FormattedCharSequence[PHASES];
    private static final FormattedCharSequence[] PERCENT = new FormattedCharSequence[101];
    private static String avatarBarName;
    private static String textLanguage = "";

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (!isAvatarBar(event.getBossEvent().getName())) {
            return;
        }
        event.setCanceled(true);

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int x = graphics.guiWidth() / 2 - WIDTH / 2;
        int y = event.getY();
        event.setIncrement(INCREMENT);

        float progress = Mth.clamp(event.getBossEvent().getProgress(), 0.0F, 1.0F);
        float elapsed = (1.0F - progress) * PHASES;
        int phase = Mth.clamp((int) Math.floor(elapsed - 1.0E-4F), 0, PHASES - 1);
        float within = Mth.clamp(elapsed - phase, 0.0F, 1.0F);
        int[] colors = COLORS[phase];

        graphics.fill(x - SHADOW_PAD_X, y - SHADOW_PAD_TOP, x + WIDTH + SHADOW_PAD_X,
                y + BAR_Y + BAR_H + SHADOW_PAD_BOTTOM, SHADOW_COLOR);
        graphics.fill(x, y + BAR_Y - 1, x + WIDTH, y + BAR_Y, colors[2] & 0x66FFFFFF);

        graphics.drawString(font, phaseLabel(phase), x + LABEL_DY, y + LABEL_DY, LABEL_COLOR, true);
        FormattedCharSequence percent = percentText(progress);
        graphics.drawString(font, percent, x + WIDTH - font.width(percent), y + LABEL_DY,
                colors[2], true);

        int pipY = y + PIP_Y;
        for (int index = 0; index < PHASES; index++) {
            int cx = x + WIDTH * (index * 2 + 1) / (PHASES * 2);
            int tone;
            if (index < phase) {
                tone = COLORS[index][2];
            } else if (index == phase) {
                int alpha = 0x50 + (int) (within * 0xAF);
                tone = (alpha << 24) | (colors[2] & 0xFFFFFF);
            } else {
                tone = 0x33000000 | (COLORS[index][1] & 0xFFFFFF);
            }
            diamond(graphics, cx, pipY, tone);
        }

        graphics.fill(x, y + BAR_Y, x + WIDTH, y + BAR_Y + BAR_H, TRACK_BG);
        graphics.fill(x + TRACK_BORDER, y + BAR_Y + TRACK_BORDER, x + WIDTH - TRACK_BORDER,
                y + BAR_Y + BAR_H - TRACK_BORDER, TRACK_INNER);

        int filled = Math.round((WIDTH - TRACK_BORDER * 2) * progress);
        if (filled > 0) {
            int left = x + TRACK_BORDER;
            int top = y + BAR_Y + TRACK_BORDER;
            int bottom = y + BAR_Y + BAR_H - TRACK_BORDER;
            graphics.fill(left, top, left + filled, bottom, colors[1]);
            graphics.fill(left, top, left + filled, top + FILL_HI_H, colors[2]);
            graphics.fill(left, bottom - FILL_LO_H, left + filled, bottom, colors[0]);
            for (int segment = 1; segment < PHASES; segment++) {
                int sx = left + (WIDTH - TRACK_BORDER * 2) * segment / PHASES;
                if (sx < left + filled) {
                    graphics.fill(sx, top, sx + 1, bottom, TICK_COLOR);
                }
            }
            int edge = Math.min(left + filled, x + WIDTH - EDGE_W);
            graphics.fill(edge - EDGE_W, top, edge, bottom, colors[2]);
            int ticks = Minecraft.getInstance().gui.getGuiTicks();
            int band = left + (int) ((ticks % BAND_PERIOD) / (float) BAND_PERIOD
                    * (filled + BAND_LEN)) - BAND_LEN;
            int from = Math.max(band, left);
            int to = Math.min(band + BAND_LEN, left + filled);
            if (to > from) {
                graphics.fill(from, top, to, bottom, BAND_COLOR);
            }
        }

        graphics.fill(x, y + BAR_Y, x + WIDTH, y + BAR_Y + 1, OUTLINE_TOP);
        graphics.fill(x, y + BAR_Y + BAR_H - 1, x + WIDTH, y + BAR_Y + BAR_H, OUTLINE_BOTTOM);
    }

    private static void diamond(GuiGraphics graphics, int cx, int y, int color) {
        graphics.fill(cx - 1, y, cx + 2, y + 7, color);
        graphics.fill(cx - 3, y + 2, cx + 4, y + 5, color);
    }

    private static FormattedCharSequence percentText(float progress) {
        int value = Math.min(100, Math.max(0, Math.round(Mth.clamp(progress, 0.0F, 1.0F) * 100.0F)));
        FormattedCharSequence cached = PERCENT[value];
        if (cached == null) {
            cached = Component.literal(value + "%").getVisualOrderText();
            PERCENT[value] = cached;
        }
        return cached;
    }

    private static FormattedCharSequence phaseLabel(int phase) {
        refreshTexts();
        return PHASE_LABELS[phase];
    }

    private static void refreshTexts() {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (PHASE_LABELS[0] == null || !language.equals(textLanguage)) {
            textLanguage = language;
            avatarBarName = Component.translatable("ymondf.avatar.bar").getString();
            for (int index = 0; index < PHASES; index++) {
                PHASE_LABELS[index] = Component.translatable("ymondf.avatar.phase." + index)
                        .getVisualOrderText();
            }
        }
    }

    private static boolean isAvatarBar(Component name) {
        refreshTexts();
        return name.getString().equals(avatarBarName);
    }

    private AvatarBarRenderer() {
    }
}
