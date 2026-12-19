package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.AcolyteEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * 三助祭渲染器：模型 / 贴图 / 动画按变体 ID 切换到 B 线交付的资源。
 */
public final class AcolyteGeoRenderer extends GeoEntityRenderer<AcolyteEntity> {

    public AcolyteGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 0.4F;
    }

    private static final class Model extends GeoModel<AcolyteEntity> {

        private static ResourceLocation asset(String path) {
            return ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, path);
        }

        @Override
        public ResourceLocation getModelResource(AcolyteEntity animatable) {
            return asset("geo/" + animatable.getVariant().id() + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(AcolyteEntity animatable) {
            return asset("textures/entity/" + animatable.getVariant().id() + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(AcolyteEntity animatable) {
            return asset("animations/" + animatable.getVariant().id() + ".animation.json");
        }
    }
}
