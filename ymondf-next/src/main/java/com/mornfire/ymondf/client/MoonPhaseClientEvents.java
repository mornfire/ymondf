package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.MoonPhases;
import com.mornfire.ymondf.mc.entity.MoonEntity;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class MoonPhaseClientEvents {
    private static final ResourceLocation HALO =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/moon_halo.png");
    private static final ResourceLocation DARK_DISC =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/black_hole.png");

    private static final float[] INTENSITY = {0.35F, 0.62F, 1.00F, 0.52F};

    private static final int[] FOG_COLOR = {0x161C38, 0x2E2350, 0x8E879C, 0x48191A};

    private static final float BLEND_STEP = 1.0F / 40.0F;

    private static boolean installed;
    private static MoonPhases phase;
    private static MoonPhases previous;
    private static float blend = 1.0F;
    private static ResourceLocation dimension;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(MoonPhaseClientEvents::onClientTick);
        NeoForge.EVENT_BUS.addListener(MoonPhaseClientEvents::onComputeFogColor);
        NeoForge.EVENT_BUS.addListener(MoonPhaseClientEvents::onRenderFog);
        NeoForge.EVENT_BUS.addListener(MoonPhaseClientEvents::onRenderGui);
        NeoForge.EVENT_BUS.addListener(MoonPhaseClientEvents::onLoggingOut);
        NeoForge.EVENT_BUS.addListener(MoonPhaseClientEvents::onDimensionChange);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            reset();
            return;
        }
        ResourceLocation now = minecraft.level.dimension().location();
        if (dimension != null && !dimension.equals(now)) {
            reset();
        }
        dimension = now;
        if (!now.equals(ArenaBuilder.DIMENSION)) {
            resetPhase();
            return;
        }
        MoonPhases found = findPhase(minecraft.level);
        if (found == null) {
            resetPhase();
            return;
        }
        if (phase == null) {
            phase = found;
            blend = 1.0F;
            return;
        }
        if (found != phase) {
            previous = phase;
            phase = found;
            blend = 0.0F;
            cuePhase(minecraft, found);
        }
        blend = Math.min(1.0F, blend + BLEND_STEP);
    }

    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        if (!active()) {
            return;
        }
        int color = currentColor();
        float dark = 0.55F + 0.20F * currentIntensity();
        event.setRed(((color >> 16) & 0xFF) / 255.0F * dark);
        event.setGreen(((color >> 8) & 0xFF) / 255.0F * dark);
        event.setBlue((color & 0xFF) / 255.0F * dark);
    }

    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!active()) {
            return;
        }
        float intensity = currentIntensity();
        event.setFarPlaneDistance(96.0F + 80.0F * intensity);
        event.setNearPlaneDistance(8.0F + 12.0F * (1.0F - intensity));
    }

    public static void onRenderGui(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!active() || minecraft.player == null) {
            return;
        }
        if (minecraft.screen != null || minecraft.options.hideGui) {
            return;
        }
        if (!minecraft.level.canSeeSky(minecraft.player.blockPosition())) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        Vec3 moon = moonDirection(minecraft.level);
        if (moon.lengthSqr() <= 1.0E-6D) {
            return;
        }
        double[] screen = project(moon.normalize(), width, height);
        if (screen == null) {
            return;
        }
        int size = (int) (height * (0.10F + 0.04F * currentIntensity()));
        if (size < 8) {
            return;
        }
        int color = currentColor();
        int alpha = (int) (155.0F * currentIntensity() * blend);
        if (alpha <= 4) {
            return;
        }
        ResourceLocation texture = phase == MoonPhases.NEW_MOON ? DARK_DISC : HALO;
        graphics.setColor(((color >> 16) & 0xFF) / 255.0F, ((color >> 8) & 0xFF) / 255.0F,
                (color & 0xFF) / 255.0F, alpha / 255.0F);
        graphics.blit(texture, (int) (screen[0] - size / 2.0D), (int) (screen[1] - size / 2.0D),
                0, 0, size, size, size, size);
        graphics.setColor(1.0F, 1.0F, 1.0F, 1.0F);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        reset();
    }

    private static boolean active() {
        Minecraft minecraft = Minecraft.getInstance();
        return installed && phase != null && minecraft.level != null
                && minecraft.level.dimension().location().equals(ArenaBuilder.DIMENSION);
    }

    private static float currentIntensity() {
        return phase == null ? 0.0F : INTENSITY[phase.ordinal()] * blend
                + (previous == null ? 0.0F : INTENSITY[previous.ordinal()] * (1.0F - blend));
    }

    private static int currentColor() {
        int current = phase == null ? 0x161C38 : FOG_COLOR[phase.ordinal()];
        if (previous == null || blend >= 1.0F) {
            return current;
        }
        int before = FOG_COLOR[previous.ordinal()];
        int red = Mth.lerpInt(blend, (before >> 16) & 0xFF, (current >> 16) & 0xFF);
        int green = Mth.lerpInt(blend, (before >> 8) & 0xFF, (current >> 8) & 0xFF);
        int blue = Mth.lerpInt(blend, before & 0xFF, current & 0xFF);
        return red << 16 | green << 8 | blue;
    }

    private static MoonPhases findPhase(ClientLevel level) {
        for (Entity entity : level.entitiesForRendering()) {
            if (entity instanceof MoonEntity moon && moon.isAlive() && !moon.isDefeated()) {
                return moon.phase();
            }
        }
        return null;
    }

    private static void cuePhase(Minecraft minecraft, MoonPhases next) {
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        float pitch = 0.7F + next.ordinal() * 0.12F;
        minecraft.level.playLocalSound(minecraft.player.getX(), minecraft.player.getY(),
                minecraft.player.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.AMBIENT, 0.45F, pitch, false);
    }

    private static void resetPhase() {
        phase = null;
        previous = null;
        blend = 1.0F;
    }

    private static void reset() {
        resetPhase();
        dimension = null;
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
        int fov = minecraft.options.fov().get();
        if (fov <= 0) {
            return null;
        }
        Matrix4f projection = minecraft.gameRenderer.getProjectionMatrix(fov);
        float m11 = projection.m11();
        if (m11 <= 0.0F) {
            return null;
        }
        double tanHalf = 1.0D / m11;
        double aspect = (double) Math.max(1, minecraft.getWindow().getWidth())
                / Math.max(1, minecraft.getWindow().getHeight());
        double ndcX = direction.dot(right) / depth / (tanHalf * aspect);
        double ndcY = direction.dot(up) / depth / tanHalf;
        double x = width * 0.5D * (1.0D + ndcX);
        double y = height * 0.5D * (1.0D - ndcY);
        if (x < -width || x > width * 2.0D || y < -height || y > height * 2.0D) {
            return null;
        }
        return new double[] {x, y};
    }

    private static Vec3 vec(Vector3f vector) {
        return new Vec3(vector.x, vector.y, vector.z);
    }

    private MoonPhaseClientEvents() {
    }
}
