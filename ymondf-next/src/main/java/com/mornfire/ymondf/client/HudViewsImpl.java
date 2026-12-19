package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.net.CameraShakeView;
import com.mornfire.ymondf.mc.net.QuestSyncView;
import com.mornfire.ymondf.mc.net.ScatterTextView;
import com.mornfire.ymondf.mc.net.ScreenFadeView;
import com.mornfire.ymondf.mc.net.WindlessLyricView;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class HudViewsImpl implements ScreenFadeView, ScatterTextView, CameraShakeView,
        WindlessLyricView, QuestSyncView {
    private static final HudViewsImpl INSTANCE = new HudViewsImpl();

    private static final int SCATTER_MAX_AGE = 400;
    private static final int SCATTER_FADE_IN = 20;
    private static final int SCATTER_FADE_OUT = 40;
    private static final int SCATTER_TINT = 0xD8DEEA;
    private static final float SCATTER_SCALE = 1.4F;

    private static final float MAX_SHAKE = 4.0F;

    private static float fadeAlpha;
    private static float fadeFrom;
    private static float fadeTo;
    private static int fadeTotal;
    private static int fadeAge;
    private static int fadeRgb = 0xFFFFFF;

    private static float shakeIntensity;
    private static int shakeTicks;

    private static final List<FormattedCharSequence> scatterLines = new ArrayList<>();
    private static boolean scatterActive;
    private static int scatterAge;
    private static String scatterText = "";

    private static String lyricText = "";
    private static int lyricAge;
    private static int lyricHold;

    public static void install() {
        ScreenFadeView.Holder.set(INSTANCE);
        ScatterTextView.Holder.set(INSTANCE);
        CameraShakeView.Holder.set(INSTANCE);
        WindlessLyricView.Holder.set(INSTANCE);
        QuestSyncView.Holder.set(INSTANCE);
    }

    @Override
    public void apply(float target, int ticks, int color) {
        fadeFrom = fadeAlpha;
        fadeTo = Mth.clamp(target, 0.0F, 1.0F);
        fadeTotal = Math.max(1, ticks);
        fadeAge = 0;
        fadeRgb = color & 0xFFFFFF;
    }

    @Override
    public void apply(boolean active, String text) {
        scatterText = text == null ? "" : text;
        scatterAge = 0;
        scatterActive = active && !scatterText.isEmpty();
        scatterLines.clear();
        if (!scatterActive) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int maxWidth = Math.max(60, (int) (Minecraft.getInstance().getWindow().getGuiScaledWidth()
                * 0.7F));
        scatterLines.addAll(font.split(Component.literal(scatterText), maxWidth));
    }

    @Override
    public void add(float intensity, int ticks) {

        if (!Float.isFinite(intensity) || intensity <= 0.0F) {
            return;
        }
        shakeIntensity = Math.max(shakeIntensity, Mth.clamp(intensity, 0.0F, MAX_SHAKE));
        shakeTicks = Math.max(shakeTicks, Math.max(0, ticks));
    }

    @Override
    public void show(int line, int holdTicks) {
        lyricText = WindlessLyrics.text(line);
        lyricAge = 0;
        lyricHold = WindlessLyrics.holdTicks(holdTicks);
    }

    @Override
    public void update(int stage, int total, String objective, boolean mwChapter,
                       List<String> done, List<String> steps) {
        QuestState.update(stage, total, objective, mwChapter, done, steps);
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (fadeAge < fadeTotal) {
            fadeAge++;
            fadeAlpha = Mth.lerp(fadeAge / (float) fadeTotal, fadeFrom, fadeTo);
        }
        if (shakeTicks > 0) {
            shakeTicks--;
        } else {
            shakeIntensity = 0.0F;
        }
        if (scatterActive && ++scatterAge > SCATTER_MAX_AGE) {
            scatterActive = false;
        }
        if (lyricHold > 0) {
            lyricAge++;
        }
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        QuestHud.render(graphics);
        drawScatter(graphics);
        drawLyric(graphics);
        drawFade(graphics);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        float amount = Float.isFinite(shakeIntensity)
                ? Mth.clamp(shakeIntensity, 0.0F, MAX_SHAKE) : 0.0F;
        if (amount <= 0.001F) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();

        float time = (minecraft.level == null ? 0.0F : (float) minecraft.level.getGameTime())
                + (float) event.getPartialTick();
        event.setYaw(event.getYaw() + Mth.sin(time * 31.0F) * amount * 2.2F);
        event.setPitch(event.getPitch() + Mth.cos(time * 23.0F) * amount * 1.6F);
        event.setRoll(event.getRoll() + Mth.sin(time * 47.0F) * amount * 1.3F);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearAll();
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        fadeAlpha = 0.0F;
        fadeFrom = 0.0F;
        fadeTo = 0.0F;
        fadeAge = fadeTotal;
        fadeRgb = 0xFFFFFF;
    }

    private static void drawFade(GuiGraphics graphics) {
        if (fadeAlpha <= 0.004F) {
            return;
        }
        int alpha = (int) (Mth.clamp(fadeAlpha, 0.0F, 1.0F) * 255.0F);
        graphics.fill(0, 0, graphics.guiWidth(), graphics.guiHeight(), alpha << 24 | fadeRgb);
    }

    private static void drawScatter(GuiGraphics graphics) {
        if (!scatterActive || scatterLines.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int alpha = (int) (255 * Math.min(
                Mth.clamp(scatterAge / (float) SCATTER_FADE_IN, 0.0F, 1.0F),
                Mth.clamp((SCATTER_MAX_AGE - scatterAge) / (float) SCATTER_FADE_OUT,
                        0.0F, 1.0F)));
        if (alpha <= 0) {
            return;
        }
        int color = alpha << 24 | SCATTER_TINT;
        int lineHeight = (int) (12 * SCATTER_SCALE);
        int y = (int) (graphics.guiHeight() * 0.16F);
        for (FormattedCharSequence line : scatterLines) {
            float width = font.width(line) * SCATTER_SCALE;
            graphics.pose().pushPose();
            graphics.pose().translate((graphics.guiWidth() - width) / 2.0F, y, 0.0F);
            graphics.pose().scale(SCATTER_SCALE, SCATTER_SCALE, 1.0F);
            graphics.drawString(font, line, 0, 0, color, true);
            graphics.pose().popPose();
            y += lineHeight;
        }
    }

    private static void drawLyric(GuiGraphics graphics) {
        if (lyricText.isEmpty() || lyricAge <= 0) {
            return;
        }
        int alpha = (int) (255 * Math.min(
                Mth.clamp(lyricAge / 8.0F, 0.0F, 1.0F),
                Mth.clamp((lyricHold - lyricAge) / 20.0F, 0.0F, 1.0F)));
        if (alpha <= 0) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        float scale = 1.25F;
        float width = font.width(lyricText) * scale;
        float x = (graphics.guiWidth() - width) / 2.0F;
        float y = graphics.guiHeight() - 36.0F;
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, Component.literal(lyricText), 0, 0,
                alpha << 24 | 0xE8EEF6, true);
        graphics.pose().popPose();
    }

    private static void clearAll() {
        fadeAlpha = 0.0F;
        fadeFrom = 0.0F;
        fadeTo = 0.0F;
        fadeAge = 0;
        fadeTotal = 0;
        fadeRgb = 0xFFFFFF;
        shakeIntensity = 0.0F;
        shakeTicks = 0;
        scatterActive = false;
        scatterAge = 0;
        scatterText = "";
        scatterLines.clear();
        lyricText = "";
        lyricAge = 0;
        lyricHold = 0;
    }

    private HudViewsImpl() {
    }
}
