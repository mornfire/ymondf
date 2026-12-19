package com.mornfire.ymondf.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import org.joml.Matrix4f;

public abstract class BillboardRenderer<T extends Entity> extends EntityRenderer<T> {
    private final float width;
    private final float height;
    private final float yOffset;

    protected BillboardRenderer(EntityRendererProvider.Context context, float width, float height,
                                float yOffset) {
        super(context);
        this.width = width;
        this.height = height;
        this.yOffset = yOffset;
        this.shadowRadius = 0.0F;
    }

    protected float alpha(T entity) {
        return 1.0F;
    }

    protected int tint(T entity) {
        return 0xFFFFFF;
    }

    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack pose,
                       MultiBufferSource buffer, int packedLight) {
        float value = alpha(entity);
        if (value <= 0.01F) {
            return;
        }
        int a = (int) (Math.min(1.0F, value) * 255.0F);
        int color = tint(entity);
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;

        VertexConsumer consumer = buffer.getBuffer(
                RenderType.entityTranslucent(getTextureLocation(entity)));
        pose.pushPose();
        pose.translate(0.0F, this.yOffset, 0.0F);
        pose.mulPose(this.entityRenderDispatcher.cameraOrientation());
        Matrix4f matrix = pose.last().pose();
        float half = this.width / 2.0F;
        vertex(consumer, matrix, -half, 0.0F, 0.0F, r, g, b, a, 0.0F, 1.0F, packedLight);
        vertex(consumer, matrix, half, 0.0F, 0.0F, r, g, b, a, 1.0F, 1.0F, packedLight);
        vertex(consumer, matrix, half, this.height, 0.0F, r, g, b, a, 1.0F, 0.0F, packedLight);
        vertex(consumer, matrix, -half, this.height, 0.0F, r, g, b, a, 0.0F, 0.0F, packedLight);
        pose.popPose();
    }

    private static void vertex(VertexConsumer consumer, Matrix4f matrix, float x, float y,
                               float z, int r, int g, int b, int a, float u, float v,
                               int light) {
        consumer.addVertex(matrix, x, y, z)
                .setColor(r, g, b, a)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(0.0F, 0.0F, 1.0F);
    }
}
