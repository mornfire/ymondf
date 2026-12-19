package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FastColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class WindlessBarRenderer {
    private static final int BAR_W = 224;
    private static final int BAR_H = 16;
    private static final int LABEL_SPACE = 14;
    private static final int BAR_GAP = 2;
    private static final int OUTLINE = 1;
    private static final int SHADOW_DX = 3;
    private static final int SHADOW_DY = 4;
    private static final int GLOSS_H = 3;
    private static final int GRADIENT_BANDS = 16;
    private static final int LABEL_DY = 3;

    private static final int TRACK_COLOR = 0xFF0B1A24;
    private static final int OUTLINE_COLOR = 0xFF3FA9C9;
    private static final int SHADOW_COLOR = 0x7C000000;
    private static final int GRADIENT_LEFT = 0xFF5FF2E8;
    private static final int GRADIENT_RIGHT = 0xFF3A6BFF;
    private static final int GLOSS_COLOR = 0x66FFFFFF;
    private static final int LABEL_COLOR = 0xFFE6FBFF;
    private static final int PERCENT_COLOR = 0xFFBFEFFF;

    private static String barName;
    private static String textLanguage = "";
    private static FormattedCharSequence nameText;
    private static String nameLanguage = "";
    private static final FormattedCharSequence[] PERCENT = new FormattedCharSequence[101];

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (!isWindlessBar(event.getBossEvent().getName())) {
            return;
        }
        event.setCanceled(true);

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int x = event.getX();
        int barY = event.getY() + LABEL_SPACE;
        int labelY = event.getY() + LABEL_DY;
        event.setIncrement(LABEL_SPACE + BAR_H + BAR_GAP);
        float progress = Mth.clamp(event.getBossEvent().getProgress(), 0.0F, 1.0F);
        int innerW = BAR_W - OUTLINE * 2;

        graphics.fill(x + SHADOW_DX, barY + SHADOW_DY, x + BAR_W + SHADOW_DX,
                barY + BAR_H + SHADOW_DY, SHADOW_COLOR);
        graphics.fill(x, barY, x + BAR_W, barY + BAR_H, TRACK_COLOR);

        int filled = Math.round(innerW * progress);
        if (filled > 0) {
            int bands = Math.max(1, Math.min(GRADIENT_BANDS, filled));
            for (int band = 0; band < bands; band++) {
                int start = filled * band / bands;
                int end = filled * (band + 1) / bands;
                if (end <= start) {
                    continue;
                }
                int middle = (start + end) / 2;
                int colorIndex = Math.min(GRADIENT_BANDS - 1, middle * GRADIENT_BANDS / innerW);
                float t = (colorIndex + 0.5F) / GRADIENT_BANDS;
                graphics.fill(x + OUTLINE + start, barY + OUTLINE, x + OUTLINE + end,
                        barY + BAR_H - OUTLINE, FastColor.ARGB32.lerp(t, GRADIENT_LEFT,
                                GRADIENT_RIGHT));
            }
            graphics.fill(x + OUTLINE, barY + OUTLINE, x + OUTLINE + filled,
                    barY + OUTLINE + GLOSS_H, GLOSS_COLOR);
        }
        graphics.renderOutline(x, barY, BAR_W, BAR_H, OUTLINE_COLOR);

        graphics.drawString(font, nameText(), x, labelY, LABEL_COLOR, true);
        FormattedCharSequence percent = percentText(progress);
        graphics.drawString(font, percent, x + BAR_W - font.width(percent), labelY,
                PERCENT_COLOR, true);
    }

    private static FormattedCharSequence nameText() {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (nameText == null || !language.equals(nameLanguage)) {
            nameLanguage = language;
            nameText = Component.translatable("ymondf.windless.bar").getVisualOrderText();
        }
        return nameText;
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

    private static boolean isWindlessBar(Component name) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (barName == null || !language.equals(textLanguage)) {
            textLanguage = language;
            barName = Component.translatable("ymondf.windless.bar").getString();
        }
        return name.getString().equals(barName);
    }

    private WindlessBarRenderer() {
    }
}
