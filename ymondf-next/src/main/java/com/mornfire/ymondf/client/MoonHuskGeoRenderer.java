package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonHuskEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class MoonHuskGeoRenderer extends GeoEntityRenderer<MoonHuskEntity> {
    public MoonHuskGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.6F;
        this.withScale(1.15F);
    }

    @Override
    public int getBlockLightLevel(MoonHuskEntity entity, BlockPos pos) {
        return 10;
    }

    private static final class Model extends GeoModel<MoonHuskEntity> {
        private static final ResourceLocation MODEL =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "geo/moon_husk.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/moon_husk.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                        "animations/moon_husk.animation.json");

        @Override
        public ResourceLocation getModelResource(MoonHuskEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MoonHuskEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MoonHuskEntity animatable) {
            return ANIMATION;
        }
    }
}
