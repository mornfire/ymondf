package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.MoonPhases;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class MoonBarRenderer {
    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/gui/moon_boss_bar.png");
    private static final int TEX_W = 256;
    private static final int TEX_H = 256;

    private static final int BAR_W = 224;
    private static final int BAR_H = 24;
    private static final int IN_X = 12;
    private static final int IN_Y = 5;
    private static final int IN_W = 200;
    private static final int IN_H = 14;
    private static final int IN_SHADE_H = 3;
    private static final int BAR_GAP = 2;

    private static final int V_FRAME = 0;
    private static final int V_TRACK = 30;
    private static final int V_GLOSS = 48;

    private static final int LABEL_COLOR = 0xFFE8E2D6;
    private static final int LABEL_SPACE = 16;
    private static final int LABEL_OFFSET = 4;
    private static final int LABEL_DY = 3;

    private static final int SHADOW_COLOR = 0x3C000000;
    private static final int SHADOW_DX = 3;
    private static final int SHADOW_DY = 4;

    private static final FormattedCharSequence[] PERCENT = new FormattedCharSequence[101];
    private static final FormattedCharSequence[] PHASE_LABELS =
            new FormattedCharSequence[MoonPhases.values().length];
    private static String phaseLabelLanguage = "";
    private static String moonBarName;
    private static String textLanguage = "";

    @SubscribeEvent
    public static void onBossBar(CustomizeGuiOverlayEvent.BossEventProgress event) {
        if (!isMoonBar(event.getBossEvent().getName())) {
            return;
        }
        event.setCanceled(true);

        GuiGraphics graphics = event.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        int x = event.getX();
        int barY = event.getY() + LABEL_SPACE;
        int labelY = event.getY() + 1;
        event.setIncrement(LABEL_SPACE + BAR_H + BAR_GAP);
        float progress = Mth.clamp(event.getBossEvent().getProgress(), 0.0F, 1.0F);
        MoonPhases phase = MoonPhases.of(progress);
        int innerX = x + IN_X;
        int innerY = barY + IN_Y;

        graphics.fill(x + SHADOW_DX, barY + SHADOW_DY, x + BAR_W + SHADOW_DX,
                barY + BAR_H + SHADOW_DY, SHADOW_COLOR);
        graphics.blit(TEXTURE, innerX, innerY, 0, 0.0F, (float) V_TRACK, IN_W, IN_H, TEX_W, TEX_H);

        int filled = Math.round(IN_W * progress);
        if (filled > 0) {
            graphics.fill(innerX, innerY, innerX + filled, innerY + IN_H, fillColor(phase));
            graphics.fill(innerX, innerY + IN_H - IN_SHADE_H, innerX + filled, innerY + IN_H,
                    shadeColor(phase));
            graphics.blit(TEXTURE, innerX, innerY, 0, 0.0F, (float) V_GLOSS, filled, IN_H, TEX_W,
                    TEX_H);
        }

        graphics.blit(TEXTURE, x, barY, 0, 0.0F, (float) V_FRAME, BAR_W, BAR_H, TEX_W, TEX_H);
        FormattedCharSequence label = phaseLabel(phase);
        graphics.drawString(font, label, x + LABEL_OFFSET, labelY + LABEL_DY, LABEL_COLOR, true);
        FormattedCharSequence percent = percentText(progress);
        graphics.drawString(font, percent, x + BAR_W - font.width(percent), labelY + LABEL_DY,
                LABEL_COLOR, true);
    }

    private static FormattedCharSequence phaseLabel(MoonPhases phase) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (!language.equals(phaseLabelLanguage)) {
            phaseLabelLanguage = language;
            java.util.Arrays.fill(PHASE_LABELS, null);
        }
        int index = phase.ordinal();
        FormattedCharSequence cached = PHASE_LABELS[index];
        if (cached == null) {
            cached = Component.translatable("ymondf.moon.phase." + phase.id()).getVisualOrderText();
            PHASE_LABELS[index] = cached;
        }
        return cached;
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

    private static int fillColor(MoonPhases phase) {
        return switch (phase) {
            case NEW_MOON -> 0xFF232B52;
            case FIRST_QUARTER -> 0xFF46376B;
            case FULL_MOON -> 0xFFB9B2C6;
            case LAST_QUARTER -> 0xFF6B2A2A;
        };
    }

    private static int shadeColor(MoonPhases phase) {
        return switch (phase) {
            case NEW_MOON -> 0xFF161C38;
            case FIRST_QUARTER -> 0xFF2E2350;
            case FULL_MOON -> 0xFF8E879C;
            case LAST_QUARTER -> 0xFF48191A;
        };
    }

    private static boolean isMoonBar(Component name) {
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        if (moonBarName == null || !language.equals(textLanguage)) {
            textLanguage = language;
            moonBarName = Component.translatable("ymondf.moon.bar").getString();
        }
        return name.getString().equals(moonBarName);
    }

    private MoonBarRenderer() {
    }
}
