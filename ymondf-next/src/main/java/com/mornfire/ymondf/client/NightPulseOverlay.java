package com.mornfire.ymondf.client;

import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class NightPulseOverlay {

    private static final int WINDOW_TICKS = 320;
    private static final int FLASH_MIN_SPAN = 40;
    private static final int FLASH_SPAN_RANGE = 64;
    private static final float FLASH_ALPHA = 0.30F;
    private static final int FLASH_COLOR = 0x3B0710;
    private static final int RING_SEGMENTS = 72;
    private static final float RING_ALPHA = 0.22F;
    private static final int RING_COLOR = 0x0A0A0C;
    private static final double FALLBACK_TAN_HALF = 0.700D;

    private static final int NIGHT_START = 13000;
    private static final int NIGHT_END = 23000;

    private static boolean installed;

    private static ResourceLocation lastDimension;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(NightPulseOverlay::onRenderGui);
        NeoForge.EVENT_BUS.addListener(NightPulseOverlay::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(NightPulseOverlay::onDimensionChange);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        reset();
    }

    private static void reset() {
        lastDimension = null;
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        if (minecraft.screen != null || minecraft.options.hideGui) {
            return;
        }
        Level level = minecraft.level;
        ResourceLocation dimension = level.dimension().location();
        if (lastDimension == null) {
            lastDimension = dimension;
            return;
        }
        if (!lastDimension.equals(dimension)) {
            lastDimension = dimension;
            return;
        }
        if (!level.dimension().equals(Level.OVERWORLD)
                && !dimension.equals(ArenaBuilder.DIMENSION)) {
            return;
        }
        if (!StoryProgress.of(minecraft.player).hasFlag(ProgressKeys.MUTATION)) {
            return;
        }
        float night = Mth.clamp(nightFactor(level), 0.0F, 1.0F);
        if (night <= 0.0F || !isNight(level)) {
            return;
        }

        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();

        Vec3 moon = moonDirection(level);

        if (moon.lengthSqr() > 1.0E-6D && level.canSeeSky(minecraft.player.blockPosition())) {
            double[] screen = project(moon.normalize(), width, height);
            if (screen != null) {
                drawRing(graphics, screen[0], screen[1], Math.max(5.0D, height * 0.022D));
            }
        }

        float pulse = flashAlpha(level, night);
        if (pulse <= 0.004F) {
            return;
        }
        int alpha = Mth.clamp((int) (pulse * 255.0F), 0, 255);
        graphics.fill(0, 0, width, height, alpha << 24 | FLASH_COLOR);

        int edge = Mth.clamp(alpha / 2, 0, 255) << 24 | FLASH_COLOR;
        graphics.fill(0, 0, width, height / 3, edge);
        graphics.fill(0, height - height / 3, width, height, edge);
    }

    private static boolean isNight(Level level) {
        int time = (int) (level.getDayTime() % 24000L);
        return time >= NIGHT_START && time <= NIGHT_END;
    }

    private static float nightFactor(Level level) {
        int time = (int) (level.getDayTime() % 24000L);
        if (time < NIGHT_START || time > NIGHT_END) {
            return 0.0F;
        }
        int middle = (NIGHT_START + NIGHT_END) / 2;
        int half = (NIGHT_END - NIGHT_START) / 2;
        return 1.0F - Math.abs(time - middle) / (float) half;
    }

    private static float flashAlpha(Level level, float night) {
        long time = level.getGameTime();
        long window = Math.floorDiv(time, (long) WINDOW_TICKS);
        int local = (int) Math.floorMod(time, (long) WINDOW_TICKS);
        int seed = mix((int) window);
        if ((seed & 7) != 0) {
            return 0.0F;
        }
        int span = FLASH_MIN_SPAN + ((seed >>> 16) % FLASH_SPAN_RANGE);
        int latestStart = Math.max(1, WINDOW_TICKS - span - 1);
        int start = (seed >>> 8) % latestStart;
        if (local < start || local >= start + span) {
            return 0.0F;
        }
        float progress = (local - start) / (float) span;
        float envelope = Mth.sin((float) Math.PI * progress);
        return Mth.clamp(envelope * night * FLASH_ALPHA, 0.0F, 1.0F);
    }

    private static Vec3 moonDirection(Level level) {
        double angle = (level.getTimeOfDay(1.0F) - 0.75D) * Math.PI * 2.0D;
        return new Vec3(-Math.sin(angle), Math.cos(angle), 0.0D);
    }

    private static double[] project(Vec3 direction, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        Camera camera = minecraft.gameRenderer.getMainCamera();
        if (!camera.isInitialized()) {
            return null;
        }
        Vec3 forward = vec(camera.getLookVector());
        Vec3 up = vec(camera.getUpVector());
        Vec3 right = vec(camera.getLeftVector()).scale(-1.0D);
        double depth = direction.dot(forward);
        if (depth <= 0.0D) {
            return null;
        }
        double tanHalf = tanHalfVertical();
        if (tanHalf <= 0.0D) {
            return null;
        }
        int windowWidth = Math.max(1, minecraft.getWindow().getWidth());
        int windowHeight = Math.max(1, minecraft.getWindow().getHeight());
        double aspect = (double) windowWidth / (double) windowHeight;
        double ndcX = direction.dot(right) / depth / (tanHalf * aspect);
        double ndcY = direction.dot(up) / depth / tanHalf;
        double screenX = width * 0.5D * (1.0D + ndcX);
        double screenY = height * 0.5D * (1.0D - ndcY);
        if (screenX < -width || screenX > width * 2.0D
                || screenY < -height || screenY > height * 2.0D) {
            return null;
        }
        return new double[] {screenX, screenY};
    }

    private static double tanHalfVertical() {
        Minecraft minecraft = Minecraft.getInstance();
        int fov = minecraft.options.fov().get();
        if (fov <= 0) {
            return FALLBACK_TAN_HALF;
        }
        Matrix4f projection = minecraft.gameRenderer.getProjectionMatrix(fov);
        float m11 = projection.m11();
        return m11 <= 0.0F ? FALLBACK_TAN_HALF : 1.0D / m11;
    }

    private static void drawRing(GuiGraphics graphics, double centerX, double centerY,
                                 double radius) {
        int color = Mth.clamp((int) (RING_ALPHA * 255.0F), 0, 255) << 24 | RING_COLOR;
        for (int index = 0; index < RING_SEGMENTS; index++) {
            double angle = Math.PI * 2.0D * index / RING_SEGMENTS;
            int x = Mth.floor(centerX + Math.cos(angle) * radius);
            int y = Mth.floor(centerY + Math.sin(angle) * radius);
            graphics.fill(x, y, x + 2, y + 2, color);
        }
    }

    private static Vec3 vec(Vector3f vector) {
        return new Vec3(vector.x, vector.y, vector.z);
    }

    private static int mix(int value) {
        int hash = value ^ 0x9E3779B9;
        hash ^= hash >>> 16;
        hash *= 0x7FEB352D;
        hash ^= hash >>> 15;
        hash *= 0x846CA68B;
        hash ^= hash >>> 16;
        return hash;
    }

    private NightPulseOverlay() {
    }
}
