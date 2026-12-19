package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonShadeEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.util.Color;

public final class MoonShadeGeoRenderer extends GeoEntityRenderer<MoonShadeEntity> {
    public MoonShadeGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.35F;
        this.withScale(1.25F);
    }

    @Override
    public int getBlockLightLevel(MoonShadeEntity entity, BlockPos pos) {
        return 15;
    }

    @Override
    public Color getRenderColor(MoonShadeEntity entity, float partialTick, int packedLight) {
        return Color.ofARGB(230, 255, 255, 255);
    }

    private static final class Model extends GeoModel<MoonShadeEntity> {
        private static final ResourceLocation MODEL =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "geo/moon_shade.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/entity/moon_shade.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                        "animations/moon_shade.animation.json");

        @Override
        public ResourceLocation getModelResource(MoonShadeEntity animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MoonShadeEntity animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MoonShadeEntity animatable) {
            return ANIMATION;
        }
    }
}
