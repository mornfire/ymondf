package com.mornfire.ymondf.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mornfire.ymondf.mc.entity.WindTornadoEntity;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector3f;

final class TornadoFx {

    private static final double HEIGHT = 32.0D;
    private static final double RADIUS = 8.0D;

    private static final float SIGMA = (float) Math.min(2.5D, 3.2D / RADIUS);

    private static final double TAU = Math.PI * 2.0D;

    private static final int VOLUME_DIVISOR = 2;

    private static final double QUERY_RANGE = 256.0D;

    private static final float FADE_TICKS = 30.0F;

    private static final float FADE_IN_TICKS = 10.0F;

    private static TextureTarget volumeTarget;

    private static boolean depthReversed;
    private static long lastDepthProbe;
    private static final java.nio.ByteBuffer DEPTH_PROBE_BUFFER =
            java.nio.ByteBuffer.allocateDirect(4).order(java.nio.ByteOrder.nativeOrder());

    private static ShaderInstance tornadoShader;
    private static ShaderInstance upsampleShader;

    private TornadoFx() {}

    static ShaderInstance tornadoShader() {
        return tornadoShader;
    }

    static ShaderInstance upsampleShader() {
        return upsampleShader;
    }

    static void setTornadoShader(ShaderInstance shader) {
        tornadoShader = shader;
    }

    static void setUpsampleShader(ShaderInstance shader) {
        upsampleShader = shader;
    }

    static void resetOnLogout() {
        TornadoGl.destroyTarget(volumeTarget);
        volumeTarget = null;
    }

    static void renderAll(RenderLevelStageEvent event, ShaderInstance shader,
                          ShaderInstance upsample, int depthTextureId) {
        if (shader == null) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null) {
            return;
        }
        Vec3 cameraPos = event.getCamera().getPosition();
        AABB query = new AABB(cameraPos, cameraPos).inflate(QUERY_RANGE);
        List<WindTornadoEntity> tornados = level.getEntitiesOfClass(WindTornadoEntity.class, query);
        if (tornados.isEmpty()) {
            return;
        }
        if (tornados.size() > 1) {
            tornados.sort(Comparator.comparingDouble(
                    tornado -> -cameraPos.distanceToSqr(tornado.position())));
        }
        for (WindTornadoEntity tornado : tornados) {
            renderTornado(event, tornado, cameraPos, shader, upsample, depthTextureId);
        }
    }

    private static void renderTornado(RenderLevelStageEvent event, WindTornadoEntity tornado,
                                      Vec3 cameraPos, ShaderInstance shader,
                                      ShaderInstance upsample, int depthTextureId) {
        Minecraft minecraft = Minecraft.getInstance();
        Level level = minecraft.level;
        if (level == null) {
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float fade = fade(tornado, partialTick);
        if (fade <= 0.001F) {
            return;
        }
        Vec3 anchor = new Vec3(
                Mth.lerp(partialTick, tornado.xOld, tornado.getX()),
                Mth.lerp(partialTick, tornado.yOld, tornado.getY()),
                Mth.lerp(partialTick, tornado.zOld, tornado.getZ()));
        double distance = cameraPos.distanceTo(anchor);

        if (distance > HEIGHT * 2.4D + 512.0D) {
            return;
        }
        double seconds = (level.getGameTime() + partialTick) / 20.0D;

        Vec3 cameraObject = cameraPos.subtract(anchor);

        Vector3f lookVector = event.getCamera().getLookVector();
        Vector3f upVector = event.getCamera().getUpVector();
        Vec3 look = new Vec3(lookVector.x, lookVector.y, lookVector.z).normalize();
        Vec3 camUp = new Vec3(upVector.x, upVector.y, upVector.z);
        Vec3 right = look.cross(camUp);
        right = right.lengthSqr() < 1.0E-8D ? new Vec3(1.0D, 0.0D, 0.0D) : right.normalize();
        Vec3 up = right.cross(look).normalize();

        RenderTarget mainTarget = minecraft.getMainRenderTarget();
        ensureVolumeTarget(mainTarget);
        probeDepthOrientation();
        mainTarget.bindWrite(false);

        try (TornadoGl.GlStateGuard guard =
                     new TornadoGl.GlStateGuard(mainTarget)) {
            RenderSystem.getModelViewStack().identity();

            RenderSystem.getModelViewStack().mul(event.getModelViewMatrix());
            RenderSystem.getModelViewStack().translate(
                    (float) (anchor.x - cameraPos.x),
                    (float) (anchor.y - cameraPos.y),
                    (float) (anchor.z - cameraPos.z));
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            RenderSystem.disableCull();

            if (volumeTarget != null) {
                volumeTarget.bindWrite(false);
                RenderSystem.viewport(0, 0, volumeTarget.width, volumeTarget.height);
                GlStateManager._clearColor(0.0F, 0.0F, 0.0F, 0.0F);
                GlStateManager._clear(16384, Minecraft.ON_OSX);

                RenderSystem.disableBlend();
                RenderSystem.disableDepthTest();
                RenderSystem.depthMask(false);

                setUniform(shader, "CameraPos",
                        (float) cameraObject.x, (float) cameraObject.y, (float) cameraObject.z);
                setUniform(shader, "Time", (float) seconds);
                setUniform(shader, "Height", (float) HEIGHT);
                setUniform(shader, "Radius", (float) RADIUS);
                setUniform(shader, "Sigma", SIGMA);
                setUniform(shader, "Fade", fade);

                setUniform(shader, "UseDepth", depthTextureId > 0 ? 1.0F : 0.0F);
                setUniform(shader, "DepthReversed", depthReversed ? 1.0F : 0.0F);
                setUniform(shader, "ViewDir", (float) look.x, (float) look.y, (float) look.z);
                setUniform(shader, "Near", 0.05F);
                setUniform(shader, "Far",
                        Math.max(128.0F, minecraft.options.getEffectiveRenderDistance() * 64.0F));
                setUniform(shader, "ScreenSize", volumeTarget.width, volumeTarget.height);
                if (depthTextureId > 0) {
                    shader.setSampler("DepthSampler", depthTextureId);
                }

                RenderSystem.setShader(() -> shader);
                BufferBuilder billboard = Tesselator.getInstance()
                        .begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
                buildBillboard(billboard, cameraObject, look, right, up);
                MeshData billboardMesh = billboard.build();
                if (billboardMesh != null) {
                    BufferUploader.drawWithShader(billboardMesh);
                }
            }

            mainTarget.bindWrite(false);
            RenderSystem.viewport(0, 0, mainTarget.width, mainTarget.height);
            if (volumeTarget != null && upsample != null) {
                RenderSystem.enableBlend();
                RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE,
                        GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                upsample.setSampler("SourceSampler", volumeTarget.getColorTextureId());
                setUniform(upsample, "ScreenSize",
                        (float) mainTarget.width, (float) mainTarget.height);
                RenderSystem.setShader(() -> upsample);
                drawFullscreen();
            }

            RenderSystem.enableBlend();
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            BufferBuilder wind = Tesselator.getInstance()
                    .begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            buildWindStreaks(wind, cameraObject, seconds, fade);
            MeshData windMesh = wind.build();
            if (windMesh != null) {
                RenderSystem.setShader(GameRenderer::getPositionColorShader);
                BufferUploader.drawWithShader(windMesh);
            }
        }
    }

    private static float fade(WindTornadoEntity tornado, float partialTick) {
        float age = tornado.tickCount + partialTick;
        float remaining = WindTornadoEntity.LIFETIME_TICKS - age;
        float fadeOut = Mth.clamp(remaining / FADE_TICKS, 0.0F, 1.0F);
        float fadeIn = Mth.clamp(age / FADE_IN_TICKS, 0.0F, 1.0F);
        return fadeOut * fadeIn;
    }

    private static void buildWindStreaks(BufferBuilder buffer, Vec3 camera,
                                         double seconds, float fade) {
        double topRadius = RADIUS;
        int column = (int) Mth.clamp(70.0D + topRadius * 2.0D, 70.0D, 190.0D);
        double baseWidth = Math.max(0.012D, topRadius * 0.005D);
        for (int i = 0; i < column; i++) {
            double t = wrap01(hash(i, 51) + seconds * (0.10D + hash(i, 52) * 0.16D));
            double spin = 2.6D + hash(i, 53) * 2.6D;
            double angle = hash(i, 54) * TAU + seconds * spin + t * 2.4D;
            double radius = Math.max(0.22D, radiusAt(t, topRadius)) * (0.96D + hash(i, 55) * 0.14D);
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = t * HEIGHT;
            double near = nearFade(x, y, z, camera);
            if (near < 0.05D) {
                continue;
            }
            double vx = -Math.sin(angle) * 0.92D;
            double vz = Math.cos(angle) * 0.92D;
            double vy = 0.30D + hash(i, 57) * 0.35D;
            double inv = 1.0D / Math.sqrt(vx * vx + vy * vy + vz * vz);
            double length = Math.max(0.5D, topRadius * 0.13D) * (0.5D + hash(i, 56) * 0.9D);
            Vec3 head = new Vec3(x, y, z);
            Vec3 tail = new Vec3(x - vx * inv * length, y - vy * inv * length, z - vz * inv * length);
            float width = (float) (baseWidth * (0.6D + hash(i, 58) * 0.8D));
            float alpha = (float) (0.55D * near) * fade;
            float tint = (float) hash(i, 59);
            streak(buffer, head, tail, camera, width,
                    0.86F + 0.10F * tint, 0.84F + 0.12F * tint, 1.0F, alpha);
        }

        int groundCount = (int) Mth.clamp(36.0D + topRadius * 1.2D, 36.0D, 100.0D);
        for (int i = 0; i < groundCount; i++) {
            double t = 0.012D + hash(i, 71) * 0.055D;
            double spin = 3.4D + hash(i, 72) * 3.2D;
            double angle = hash(i, 73) * TAU + seconds * spin;
            double radius = topRadius * (0.45D + hash(i, 74) * 1.25D);
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = t * HEIGHT + 0.04D;
            double near = nearFade(x, y, z, camera);
            if (near < 0.05D) {
                continue;
            }
            double length = Math.max(0.4D, topRadius * 0.12D) * (0.5D + hash(i, 75) * 1.0D);
            Vec3 head = new Vec3(x, y, z);
            Vec3 tail = new Vec3(x + Math.sin(angle) * length, y, z - Math.cos(angle) * length);
            float width = (float) (baseWidth * (0.5D + hash(i, 76) * 0.7D));
            float alpha = (float) (0.34D * near) * fade;
            streak(buffer, head, tail, camera, width, 0.74F, 0.70F, 0.92F, alpha);
        }

        int specks = (int) Mth.clamp(24.0D + topRadius * 0.6D, 24.0D, 64.0D);
        for (int i = 0; i < specks; i++) {
            double t = wrap01(hash(i, 81) + seconds * (0.16D + hash(i, 82) * 0.20D));
            double angle = hash(i, 83) * TAU + seconds * (4.0D + hash(i, 84) * 3.0D) + t * 2.0D;
            double radius = Math.max(0.22D, radiusAt(t, topRadius)) * (1.0D + hash(i, 85) * 0.25D);
            double x = Math.cos(angle) * radius;
            double z = Math.sin(angle) * radius;
            double y = t * HEIGHT;
            float near = nearFade(x, y, z, camera);
            if (near <= 0.001F) {
                continue;
            }
            float dotRadius = (float) Math.max(0.03D, topRadius * 0.004D);
            dot(buffer, new Vec3(x, y, z), camera, dotRadius, 0.92F, 0.90F, 1.0F, 0.55F * near * fade);
        }
    }

    private static void streak(BufferBuilder buffer, Vec3 head, Vec3 tail, Vec3 camera, float width,
                               float r, float g, float b, float alpha) {
        Vec3 dir = head.subtract(tail);
        if (dir.lengthSqr() < 1.0E-9D) {
            return;
        }
        dir = dir.normalize();
        Vec3 side = dir.cross(camera.subtract(head));
        if (side.lengthSqr() < 1.0E-9D) {
            return;
        }
        side = side.normalize().scale(width);
        vertex(buffer, head.x - side.x, head.y - side.y, head.z - side.z, r, g, b, alpha);
        vertex(buffer, head.x + side.x, head.y + side.y, head.z + side.z, r, g, b, alpha);
        vertex(buffer, tail.x + side.x, tail.y + side.y, tail.z + side.z, r, g, b, 0.0F);
        vertex(buffer, head.x - side.x, head.y - side.y, head.z - side.z, r, g, b, alpha);
        vertex(buffer, tail.x + side.x, tail.y + side.y, tail.z + side.z, r, g, b, 0.0F);
        vertex(buffer, tail.x - side.x, tail.y - side.y, tail.z - side.z, r, g, b, 0.0F);
    }

    private static void dot(BufferBuilder buffer, Vec3 center, Vec3 camera, float radius,
                            float r, float g, float b, float alpha) {
        Vec3 look = center.subtract(camera);
        if (look.lengthSqr() < 1.0E-9D) {
            return;
        }
        Vec3 up = new Vec3(0.0D, 1.0D, 0.0D);
        Vec3 right = look.cross(up);
        if (right.lengthSqr() < 1.0E-6D) {
            right = new Vec3(1.0D, 0.0D, 0.0D);
        }
        right = right.normalize().scale(radius);
        up = right.cross(look).normalize().scale(radius);
        int segments = 6;
        for (int i = 0; i < segments; i++) {
            float a0 = (float) (TAU * i / segments);
            float a1 = (float) (TAU * (i + 1) / segments);
            vertex(buffer, center.x, center.y, center.z, r, g, b, alpha);
            vertex(buffer, center.x + right.x * Math.cos(a0) + up.x * Math.sin(a0),
                    center.y + right.y * Math.cos(a0) + up.y * Math.sin(a0),
                    center.z + right.z * Math.cos(a0) + up.z * Math.sin(a0),
                    r, g, b, 0.0F);
            vertex(buffer, center.x + right.x * Math.cos(a1) + up.x * Math.sin(a1),
                    center.y + right.y * Math.cos(a1) + up.y * Math.sin(a1),
                    center.z + right.z * Math.cos(a1) + up.z * Math.sin(a1),
                    r, g, b, 0.0F);
        }
    }

    private static double radiusAt(double t, double topRadius) {
        double growth = smoothstep(0.08D, 1.0D, t);
        double radius = topRadius * (0.16D + 0.84D * Math.pow(growth, 1.20D));
        radius += topRadius * 0.18D * Math.exp(-t * 14.0D);
        return Math.max(0.22D, radius);
    }

    private static void vertex(BufferBuilder buffer, double x, double y, double z,
                               float r, float g, float b, float alpha) {
        buffer.addVertex((float) x, (float) y, (float) z).setColor(
                Math.round(Mth.clamp(r, 0.0F, 1.0F) * 255.0F),
                Math.round(Mth.clamp(g, 0.0F, 1.0F) * 255.0F),
                Math.round(Mth.clamp(b, 0.0F, 1.0F) * 255.0F),
                Math.round(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F));
    }

    private static void buildBillboard(BufferBuilder buffer, Vec3 camera, Vec3 look, Vec3 right,
                                       Vec3 up) {
        double distance = 12.0D;

        double half = distance * 3.2D;
        Vec3 center = camera.add(look.scale(distance));
        Vec3 horizontal = right.scale(half);
        Vec3 vertical = up.scale(half);
        Vec3 a = center.subtract(horizontal).subtract(vertical);
        Vec3 b = center.add(horizontal).subtract(vertical);
        Vec3 c = center.add(horizontal).add(vertical);
        Vec3 d = center.subtract(horizontal).add(vertical);
        billboardVertex(buffer, a);
        billboardVertex(buffer, b);
        billboardVertex(buffer, c);
        billboardVertex(buffer, a);
        billboardVertex(buffer, c);
        billboardVertex(buffer, d);
    }

    private static void billboardVertex(BufferBuilder buffer, Vec3 point) {
        buffer.addVertex((float) point.x, (float) point.y, (float) point.z);
    }

    private static void probeDepthOrientation() {
        long now = System.currentTimeMillis();
        if (now - lastDepthProbe < 1000L) {
            return;
        }
        lastDepthProbe = now;
        Minecraft minecraft = Minecraft.getInstance();
        RenderTarget main = minecraft.getMainRenderTarget();
        if (main == null || main.width <= 1 || main.height <= 1) {
            return;
        }
        int x = main.width / 2;
        float bottom = readDepth(main, x, Math.max(1, main.height / 8));
        float top = readDepth(main, x, Math.max(1, main.height - main.height / 8));
        if (Math.abs(bottom - top) > 1.0E-5F) {
            depthReversed = bottom > top;
        }
    }

    private static float readDepth(RenderTarget target, int x, int y) {
        DEPTH_PROBE_BUFFER.clear();

        int previous = GlStateManager._getInteger(36006);
        GlStateManager._glBindFramebuffer(36160, target.frameBufferId);
        GlStateManager._readPixels(x, y, 1, 1, 6402, 5126, DEPTH_PROBE_BUFFER);
        GlStateManager._glBindFramebuffer(36160, previous);
        return DEPTH_PROBE_BUFFER.getFloat(0);
    }

    private static void drawFullscreen() {
        BufferBuilder buffer = Tesselator.getInstance()
                .begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION);
        buffer.addVertex(-1.0F, -1.0F, 0.0F);
        buffer.addVertex(1.0F, -1.0F, 0.0F);
        buffer.addVertex(1.0F, 1.0F, 0.0F);
        buffer.addVertex(-1.0F, -1.0F, 0.0F);
        buffer.addVertex(1.0F, 1.0F, 0.0F);
        buffer.addVertex(-1.0F, 1.0F, 0.0F);
        MeshData mesh = buffer.build();
        if (mesh != null) {
            BufferUploader.drawWithShader(mesh);
        }
    }

    private static void ensureVolumeTarget(RenderTarget mainTarget) {
        int width = Math.max(1, mainTarget.width / VOLUME_DIVISOR);
        int height = Math.max(1, mainTarget.height / VOLUME_DIVISOR);
        if (volumeTarget == null) {
            volumeTarget = new TextureTarget(width, height, false, Minecraft.ON_OSX);
            volumeTarget.setFilterMode(9729);
        } else if (volumeTarget.width != width || volumeTarget.height != height) {
            volumeTarget.resize(width, height, Minecraft.ON_OSX);
            volumeTarget.setFilterMode(9729);
        }
    }

    private static void setUniform(ShaderInstance shader, String name, float value) {
        if (shader.getUniform(name) != null) {
            shader.getUniform(name).set(value);
        }
    }

    private static void setUniform(ShaderInstance shader, String name, float x, float y) {
        if (shader.getUniform(name) != null) {
            shader.getUniform(name).set(x, y);
        }
    }

    private static void setUniform(ShaderInstance shader, String name, float x, float y, float z) {
        if (shader.getUniform(name) != null) {
            shader.getUniform(name).set(x, y, z);
        }
    }

    private static float nearFade(double x, double y, double z, Vec3 camera) {
        double dx = x - camera.x;
        double dy = y - camera.y;
        double dz = z - camera.z;
        return (float) smoothstep(0.6D, 2.4D, Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    private static double wrap01(double value) {
        return value - Math.floor(value);
    }

    private static double smoothstep(double edge0, double edge1, double value) {
        double t = Mth.clamp((value - edge0) / (edge1 - edge0), 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t);
    }

    private static double hash(int index, int salt) {
        int h = index * 0x27D4EB2D ^ salt * 0x165667B1;
        h = (h ^ (h >>> 15)) * 0x85EBCA6B;
        h = (h ^ (h >>> 13)) * 0xC2B2AE35;
        h ^= h >>> 16;
        return (h & 0x7FFFFFFF) / (double) 0x7FFFFFFF;
    }
}
