package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.ShellEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

public final class ShellGeoRenderer extends GeoEntityRenderer<ShellEntity> {

    public ShellGeoRenderer(EntityRendererProvider.Context context) {
        super(context, new Model());
        this.shadowRadius = 1.0F;
    }

    private static final class Model extends GeoModel<ShellEntity> {

        private static ResourceLocation asset(String path) {
            return ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, path);
        }

        @Override
        public ResourceLocation getModelResource(ShellEntity animatable) {
            return asset("geo/shell.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(ShellEntity animatable) {
            return asset("textures/entity/shell.png");
        }

        @Override
        public ResourceLocation getAnimationResource(ShellEntity animatable) {
            return asset("animations/shell.animation.json");
        }
    }
}
