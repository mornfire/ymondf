package com.mornfire.ymondf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

public final class MoonAvatarGeoRenderer extends GeoEntityRenderer<MoonAvatarEntity> {
    private static final ResourceLocation HALO =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                    "textures/entity/moon_avatar_halo.png");

    private static final float[] HALO_SCALE = {2.0F, 2.3F, 2.7F, 2.4F};
    private static final float[] HALO_ALPHA = {0.55F, 0.75F, 1.00F, 0.68F};
    private static final float HALO_DISTANCE = 1.25F;
    private static final float HALO_HEIGHT = 1.9F;

    private static final Vector3f FALLBACK_BACK = new Vector3f(0.0F, 0.0F, 1.0F);

    private final Vector3f haloCenter = new Vector3f();
    private final Vector3f haloBack = new Vector3f();

    public MoonAvatarGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.8F;
    }

    @Override
    public int getBlockLightLevel(MoonAvatarEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public Color getRenderColor(MoonAvatarEntity entity, float partialTick, int packedLight) {
        int alpha = (int) (Mth.clamp(entity.getAlpha(), 0.0F, 1.0F) * 255.0F);
        if (entity.getFlash() > 0) {

            return Color.ofARGB(alpha, 255, 105, 105);
        }
        return Color.ofARGB(alpha, 255, 255, 255);
    }

    @Override
    public RenderType getRenderType(MoonAvatarEntity entity, ResourceLocation texture,
                                    MultiBufferSource buffer, float partialTick) {
        if (entity.getAlpha() < 0.995F) {
            return RenderType.entityTranslucent(texture);
        }
        return super.getRenderType(entity, texture, buffer, partialTick);
    }

    @Override
    public void render(MoonAvatarEntity entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        drawHalo(entity, partialTick, pose, buffer);
        super.render(entity, entityYaw, partialTick, pose, buffer, packedLight);
    }

    private void drawHalo(MoonAvatarEntity entity, float partialTick, PoseStack pose,
                          MultiBufferSource buffer) {

        if (entity.getAlpha() < 0.995F) {
            return;
        }
        int phase = entity.getPhase();
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition();
        haloCenter.set((float) entity.getX(), (float) (entity.getY() + HALO_HEIGHT),
                (float) entity.getZ());
        haloBack.set(haloCenter.x - (float) camera.x, haloCenter.y - (float) camera.y,
                haloCenter.z - (float) camera.z);
        if (haloBack.lengthSquared() < 1.0E-4F) {
            haloBack.set(FALLBACK_BACK);
        }
        haloBack.normalize().mul(HALO_DISTANCE);
        float alpha = HALO_ALPHA[phase] * entity.getHalo() * entity.getAlpha();
        if (alpha <= 0.001F) {
            return;
        }
        float spin = (entity.tickCount + partialTick) * 0.15F;
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(HALO));

        pose.pushPose();
        pose.translate(haloCenter.x - entity.getX() + haloBack.x,
                haloCenter.y - entity.getY() + haloBack.y,
                haloCenter.z - entity.getZ() + haloBack.z);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(spin));
        Matrix4f matrix = pose.last().pose();

        float u0 = phase * 0.25F;
        float u1 = u0 + 0.25F;
        float v0 = 0.02F;
        float v1 = 0.98F;
        float size = HALO_SCALE[phase] * 0.5F;
        int argb = (int) (alpha * 255.0F);
        vertex(consumer, matrix, -size, -size, u0, v1, argb);
        vertex(consumer, matrix, size, -size, u1, v1, argb);
        vertex(consumer, matrix, size, size, u1, v0, argb);
        vertex(consumer, matrix, -size, size, u0, v0, argb);
        pose.popPose();
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y,
                               float u, float v, int alpha) {
        consumer.addVertex(matrix, x, y, 0.0F)
                .setColor(255, 250, 244, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 0.0F, 1.0F);
    }

    private static final class Model extends GeoModel<MoonAvatarEntity> {
        private static final ResourceLocation MODEL =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "geo/moonweg.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/moonweg.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "animations/moonweg.animation.json");

        @Override
        public ResourceLocation getModelResource(MoonAvatarEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MoonAvatarEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MoonAvatarEntity animatable) {
            return ANIMATION;
        }
    }
}
