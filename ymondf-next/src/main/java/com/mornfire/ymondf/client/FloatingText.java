package com.mornfire.ymondf.client;

import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

public final class FloatingText {
    private static final int FADE_IN = 20;
    private static final int FADE_OUT = 20;
    private static final float MIN_SCALE = 1.05F;
    private static final float MAX_SCALE = 1.35F;
    private static final int TINT = 0xF2F4FA;

    private static final List<Line> LINES = new ArrayList<>();
    private static final RandomSource RANDOM = RandomSource.create();

    private static final class Line {
        private final String text;
        private final float x;
        private final float y;
        private final float driftX;
        private final float driftY;
        private final float angle;
        private final float spin;
        private final float scale;
        private final int lifespan;
        private int age;

        private Line(String text, float x, float y, float driftX, float driftY, float angle,
                     float spin, float scale, int lifespan) {
            this.text = text;
            this.x = x;
            this.y = y;
            this.driftX = driftX;
            this.driftY = driftY;
            this.angle = angle;
            this.spin = spin;
            this.scale = scale;
            this.lifespan = lifespan;
        }
    }

    public static void spawn(String text, int lifespanTicks) {
        if (text == null || text.isEmpty()) {
            return;
        }
        int lifespan = Math.max(FADE_IN + FADE_OUT + 20, lifespanTicks);
        float baseX = 0.32F + RANDOM.nextFloat() * 0.36F;
        float baseY = 0.16F + RANDOM.nextFloat() * 0.34F;
        float driftX = (RANDOM.nextFloat() - 0.5F) * 0.20F;
        float driftY = (RANDOM.nextFloat() - 0.5F) * 0.20F;
        float angle = -3.0F + RANDOM.nextFloat() * 6.0F;
        float spin = (RANDOM.nextFloat() - 0.5F) * 0.05F;
        float scale = MIN_SCALE + RANDOM.nextFloat() * (MAX_SCALE - MIN_SCALE);
        LINES.add(new Line(text, baseX, baseY, driftX, driftY, angle, spin, scale, lifespan));
    }

    public static void clear() {
        LINES.clear();
    }

    public static boolean isEmpty() {
        return LINES.isEmpty();
    }

    public static void tick() {
        LINES.removeIf(line -> ++line.age > line.lifespan);
    }

    public static void render(GuiGraphics graphics, Font font) {
        if (LINES.isEmpty()) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        for (Line line : LINES) {
            float alpha = alpha(line.age, line.lifespan);
            if (alpha <= 0.01F) {
                continue;
            }
            int visible = visibleChars(line.age, line.text);
            if (visible <= 0) {
                continue;
            }
            String slice = line.text.substring(0, visible);
            float ageRatio = line.age / (float) line.lifespan;
            float centerX = (line.x + line.driftX * line.age * 0.01F) * width
                    + Mth.sin(ageRatio * Mth.TWO_PI) * 3.0F;
            float centerY = (line.y + line.driftY * line.age * 0.01F) * height
                    + Mth.cos(ageRatio * Mth.TWO_PI * 0.8F) * 2.0F;
            float rotation = line.angle + line.spin * line.age;
            int textWidth = (int) (font.width(slice) * line.scale);
            int color = ((int) (alpha * 255.0F) << 24) | TINT;

            graphics.pose().pushPose();
            graphics.pose().translate(centerX - textWidth / 2.0F, centerY, 0.0F);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(rotation));
            graphics.pose().scale(line.scale, line.scale, 1.0F);
            graphics.drawString(font, slice, 0, 0, color, true);
            graphics.pose().popPose();
        }
    }

    private static float alpha(int age, int lifespan) {
        if (age < FADE_IN) {
            return Mth.clamp(age / (float) FADE_IN, 0.0F, 1.0F);
        }
        int fadeStart = lifespan - FADE_OUT;
        if (age >= fadeStart) {
            return Mth.clamp((lifespan - age) / (float) FADE_OUT, 0.0F, 1.0F);
        }
        return 1.0F;
    }

    private static int visibleChars(int age, String text) {
        if (age >= FADE_IN) {
            return text.length();
        }
        return Math.min(text.length(),
                (int) Math.ceil(text.length() * (age + 1) / (float) FADE_IN));
    }

    private FloatingText() {
    }
}
