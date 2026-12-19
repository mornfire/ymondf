package com.mornfire.ymondf.client;

import com.mornfire.ymondf.mc.entity.WindlessEntity;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;

public final class WindlessGeoRenderer {
    public static EntityRenderer<WindlessEntity> create(EntityRendererProvider.Context context) {
        return new WindlessRenderer(context);
    }

    private WindlessGeoRenderer() {
    }
}
