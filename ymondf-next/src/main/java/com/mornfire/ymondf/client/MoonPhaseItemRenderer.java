package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.item.MoonPhaseDiscItem;
import com.mornfire.ymondf.mc.registry.ModItems;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoItemRenderer;

public final class MoonPhaseItemRenderer extends GeoItemRenderer<MoonPhaseDiscItem> {
    private static final IClientItemExtensions EXTENSION = new IClientItemExtensions() {
        private MoonPhaseItemRenderer renderer;

        @Override
        public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (this.renderer == null) {
                this.renderer = new MoonPhaseItemRenderer();
            }
            return this.renderer;
        }
    };

    public MoonPhaseItemRenderer() {
        super(new Model());
        this.withScale(0.5F);
    }

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(EXTENSION, ModItems.MOON_PHASE_DISC.get());
    }

    private static final class Model extends GeoModel<MoonPhaseDiscItem> {
        private static final ResourceLocation MODEL =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "geo/moon_phase.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/item/moon_phase.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                        "animations/moon_phase.animation.json");

        @Override
        public ResourceLocation getModelResource(MoonPhaseDiscItem animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MoonPhaseDiscItem animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MoonPhaseDiscItem animatable) {
            return ANIMATION;
        }
    }
}
