package com.mornfire.ymondf.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Matrix4fStack;

final class TornadoGl {
    private TornadoGl() {}

    static final class GlStateGuard implements AutoCloseable {
        private final Matrix4fStack modelViewStack = RenderSystem.getModelViewStack();
        private final float[] shaderColor = RenderSystem.getShaderColor().clone();
        private final int viewportWidth;
        private final int viewportHeight;

        private final int depthFunc;

        GlStateGuard(RenderTarget mainTarget) {
            this.viewportWidth = mainTarget.width;
            this.viewportHeight = mainTarget.height;
            this.depthFunc = GlStateManager._getInteger(2932);
            this.modelViewStack.pushMatrix();
        }

        @Override
        public void close() {
            this.modelViewStack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.setShaderColor(shaderColor[0], shaderColor[1], shaderColor[2], shaderColor[3]);
            RenderSystem.viewport(0, 0, viewportWidth, viewportHeight);
            RenderSystem.depthFunc(this.depthFunc);
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.enableCull();
            RenderSystem.disableBlend();

            RenderSystem.defaultBlendFunc();
        }
    }

    static void destroyTarget(TextureTarget target) {
        if (target != null) {
            target.destroyBuffers();
        }
    }
}
