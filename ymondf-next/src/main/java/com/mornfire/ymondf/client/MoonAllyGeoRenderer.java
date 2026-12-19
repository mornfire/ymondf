package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonAllyEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class MoonAllyGeoRenderer extends GeoEntityRenderer<MoonAllyEntity> {
    public MoonAllyGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.4F;
    }

    private static final class Model extends GeoModel<MoonAllyEntity> {
        private static final ResourceLocation MODEL =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "geo/moonweg.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/moon_ally.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                        "animations/moonweg.animation.json");

        @Override
        public ResourceLocation getModelResource(MoonAllyEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MoonAllyEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MoonAllyEntity animatable) {
            return ANIMATION;
        }
    }
}
