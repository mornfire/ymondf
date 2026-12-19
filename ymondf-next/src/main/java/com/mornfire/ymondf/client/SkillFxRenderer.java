package com.mornfire.ymondf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.mornfire.ymondf.core.ModId;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.joml.Matrix4f;

@EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
public final class SkillFxRenderer {
    private static final ResourceLocation GLOW =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_glow.png");
    private static final ResourceLocation RING =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_ring.png");
    private static final ResourceLocation BEAM =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_beam.png");
    private static final ResourceLocation SLASH =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/environment/fx_slash.png");

    private static final int MAX_EFFECTS = 512;
    private static final List<Fx> EFFECTS = new ArrayList<>();

    private static final Matrix4f IDENTITY = new Matrix4f();

    private static final class Fx {
        private final int kind;
        private final Vec3 at;
        private final Vec3 to;
        private final int color;
        private final float size;
        private final float param;
        private final int life;
        private int age;

        private Fx(int kind, Vec3 at, Vec3 to, int color, float size, float param, int life) {
            this.kind = kind;
            this.at = at;
            this.to = to;
            this.color = color;
            this.size = size;
            this.param = param;
            this.life = life;
        }
    }

    public static void add(int kind, Vec3 at, Vec3 to, int color, float size, int life,
                           float param) {
        if (EFFECTS.size() >= MAX_EFFECTS || at == null || to == null) {
            return;
        }
        if (!Float.isFinite(size) || !Float.isFinite(param) || size <= 0.0F || life <= 0) {
            return;
        }
        EFFECTS.add(new Fx(Mth.clamp(kind, 0, 8), at, to, color, size, param, life));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        EFFECTS.removeIf(fx -> ++fx.age >= fx.life);
    }

    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        EFFECTS.clear();
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        EFFECTS.clear();
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || EFFECTS.isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource buffer = minecraft.renderBuffers().bufferSource();
        Vec3 camera = event.getCamera().getPosition();
        for (Fx fx : EFFECTS) {
            render(fx, pose, buffer, camera);
        }
    }

    private static void render(Fx fx, PoseStack pose, MultiBufferSource buffer, Vec3 camera) {
        float t = Mth.clamp(fx.age / (float) fx.life, 0.0F, 1.0F);
        int alpha = (int) ((1.0F - t) * 255.0F);
        int argb = (alpha << 24) | (fx.color & 0xFFFFFF);
        switch (fx.kind) {
            case 0 -> ring(pose, buffer, camera, fx.at, fx.size * (0.6F + 0.6F * t),
                    fx.param + t * 90.0F, argb);
            case 1 -> beam(buffer, camera, fx.at, fx.to, fx.size, argb);
            case 2 -> slash(pose, buffer, camera, fx.at, fx.size, fx.param, argb);
            case 3 -> pillar(pose, buffer, camera, fx.at, fx.size, argb);
            case 4 -> nova(pose, buffer, camera, fx.at, fx.size * (0.4F + 1.2F * t), argb);
            case 5 -> vortex(pose, buffer, camera, fx.at, fx.size, t, fx.param, argb);
            case 6 -> wall(pose, buffer, camera, fx.at, fx.size, fx.param, argb);
            case 7 -> meteor(pose, buffer, camera, fx.at, fx.to, fx.size, t, argb);
            case 8 -> groundField(pose, buffer, camera, fx.at, fx.size, t, argb);
            default -> nova(pose, buffer, camera, fx.at, fx.size, argb);
        }
    }

    private static void ring(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                             float radius, float spin, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(RING));
        pose.pushPose();
        translate(pose, at, camera);
        pose.mulPose(Axis.YP.rotationDegrees(spin));
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(radius, radius, 1.0F);
        quad(consumer, pose.last().pose(), argb);
        pose.popPose();
    }

    private static void beam(MultiBufferSource buffer, Vec3 camera, Vec3 at, Vec3 to,
                             float width, int argb) {
        Vec3 from = at;
        Vec3 end = to;
        if (from.distanceToSqr(end) < 0.01D) {
            end = at.add(0.0D, Math.max(1.0D, width), 0.0D);
        }
        beamQuad(buffer, camera, from, end, BEAM, width, argb);
    }

    private static void slash(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                              float size, float yaw, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(SLASH));
        pose.pushPose();
        translate(pose, at, camera);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        pose.scale(size, size * 0.6F, 1.0F);
        quad(consumer, pose.last().pose(), argb);
        pose.popPose();
    }

    private static void pillar(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                               float height, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(BEAM));
        pose.pushPose();
        translate(pose, at, camera);
        Matrix4f matrix = pose.last().pose();
        float width = Math.max(0.15F, height * 0.12F);
        verticalQuad(consumer, matrix, width, height, true, argb);
        verticalQuad(consumer, matrix, width, height, false, argb);
        pose.popPose();
    }

    private static void nova(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                             float size, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        pose.pushPose();
        translate(pose, at, camera);
        pose.mulPose(Minecraft.getInstance().gameRenderer.getMainCamera().rotation());
        pose.scale(size, size, 1.0F);
        quad(consumer, pose.last().pose(), argb);
        pose.popPose();
    }

    private static void vortex(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                               float size, float t, float param, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(RING));
        for (int layer = 0; layer < 3; layer++) {
            float radius = size * (0.5F + 0.2F * t) * (1.0F - layer * 0.18F);
            float spin = param + t * 360.0F + layer * 40.0F;
            pose.pushPose();
            translate(pose, at.add(0.0D, layer * size * 0.35D, 0.0D), camera);
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            pose.mulPose(Axis.XP.rotationDegrees(90.0F));
            pose.scale(radius, radius, 1.0F);
            quad(consumer, pose.last().pose(), argb);
            pose.popPose();
        }
    }

    private static void wall(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                             float width, float yaw, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(GLOW));
        pose.pushPose();
        translate(pose, at, camera);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        Matrix4f matrix = pose.last().pose();
        float half = width * 0.5F;
        float height = width * 0.8F;
        vertex(consumer, matrix, -half, 0.0F, 0.0F, argb, 0.0F, 1.0F);
        vertex(consumer, matrix, half, 0.0F, 0.0F, argb, 1.0F, 1.0F);
        vertex(consumer, matrix, half, height, 0.0F, argb, 1.0F, 0.0F);
        vertex(consumer, matrix, -half, height, 0.0F, argb, 0.0F, 0.0F);
        pose.popPose();
    }

    private static void meteor(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                               Vec3 to, float size, float t, int argb) {
        Vec3 from = to.distanceToSqr(at) < 0.01D
                ? at.add(0.0D, Math.max(2.0D, size), 0.0D) : to;
        beamQuad(buffer, camera, from, at, BEAM, Math.max(0.2F, size * 0.18F), argb);
        nova(pose, buffer, camera, at, size * (0.3F + 0.7F * t), argb);
    }

    private static void groundField(PoseStack pose, MultiBufferSource buffer, Vec3 camera, Vec3 at,
                                    float size, float t, int argb) {
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(RING));
        float radius = size * t;
        if (radius <= 0.05F) {
            return;
        }
        pose.pushPose();
        translate(pose, at, camera);
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.scale(radius, radius, 1.0F);
        quad(consumer, pose.last().pose(), argb);
        pose.popPose();
    }

    private static void beamQuad(MultiBufferSource buffer, Vec3 camera, Vec3 from, Vec3 to,
                                 ResourceLocation texture, float width, int argb) {
        double ax = from.x - camera.x;
        double ay = from.y - camera.y;
        double az = from.z - camera.z;
        double bx = to.x - camera.x;
        double by = to.y - camera.y;
        double bz = to.z - camera.z;
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-3D) {
            return;
        }
        dx /= length;
        dy /= length;
        dz /= length;
        double aLength = Math.sqrt(ax * ax + ay * ay + az * az);
        if (aLength < 1.0E-3D) {
            return;
        }
        double uax = ax / aLength;
        double uay = ay / aLength;
        double uaz = az / aLength;
        double nx = dy * uaz - dz * uay;
        double ny = dz * uax - dx * uaz;
        double nz = dx * uay - dy * uax;
        double nLength = Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (nLength < 1.0E-3D) {
            return;
        }
        double half = width * 0.5D / nLength;
        double sx = nx * half;
        double sy = ny * half;
        double sz = nz * half;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(texture));
        Matrix4f matrix = IDENTITY;
        vertex(consumer, matrix, (float) (ax - sx), (float) (ay - sy), (float) (az - sz), argb,
                0.0F, 1.0F);
        vertex(consumer, matrix, (float) (ax + sx), (float) (ay + sy), (float) (az + sz), argb,
                1.0F, 1.0F);
        vertex(consumer, matrix, (float) (bx + sx), (float) (by + sy), (float) (bz + sz), argb,
                1.0F, 0.0F);
        vertex(consumer, matrix, (float) (bx - sx), (float) (by - sy), (float) (bz - sz), argb,
                0.0F, 0.0F);
    }

    private static void verticalQuad(VertexConsumer consumer, Matrix4f matrix, float width,
                                     float height, boolean alongX, int argb) {
        float half = width * 0.5F;
        float ax = alongX ? half : 0.0F;
        float az = alongX ? 0.0F : half;
        vertex(consumer, matrix, -ax, 0.0F, -az, argb, 0.0F, 1.0F);
        vertex(consumer, matrix, ax, 0.0F, az, argb, 1.0F, 1.0F);
        vertex(consumer, matrix, ax, height, az, argb, 1.0F, 0.0F);
        vertex(consumer, matrix, -ax, height, -az, argb, 0.0F, 0.0F);
    }

    private static void translate(PoseStack pose, Vec3 at, Vec3 camera) {
        pose.translate(at.x - camera.x, at.y - camera.y, at.z - camera.z);
    }

    private static void quad(VertexConsumer consumer, Matrix4f matrix, int argb) {
        vertex(consumer, matrix, -1.0F, -1.0F, 0.0F, argb, 0.0F, 1.0F);
        vertex(consumer, matrix, 1.0F, -1.0F, 0.0F, argb, 1.0F, 1.0F);
        vertex(consumer, matrix, 1.0F, 1.0F, 0.0F, argb, 1.0F, 0.0F);
        vertex(consumer, matrix, -1.0F, 1.0F, 0.0F, argb, 0.0F, 0.0F);
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y,
                               float z, int argb, float u, float v) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(argb)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 0.0F, 1.0F);
    }

    private SkillFxRenderer() {
    }
}
