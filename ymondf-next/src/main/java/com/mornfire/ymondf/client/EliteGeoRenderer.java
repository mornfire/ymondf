package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.EliteEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 三精英共用一套渲染器，模型/贴图/动画按变体切换（资源由 B 线交付）。
 */
public final class EliteGeoRenderer extends GeoEntityRenderer<EliteEntity> {

    public EliteGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.6F;
    }

    private static final class Model extends GeoModel<EliteEntity> {

        private static ResourceLocation asset(String path) {
            return ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, path);
        }

        private static String variant(EliteEntity entity) {
            return entity.getVariant().id();
        }

        @Override
        public ResourceLocation getModelResource(EliteEntity animatable) {
            return asset("geo/" + variant(animatable) + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(EliteEntity animatable) {
            return asset("textures/entity/" + variant(animatable) + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(EliteEntity animatable) {
            return asset("animations/" + variant(animatable) + ".animation.json");
        }
    }
}
