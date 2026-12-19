package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.item.MoonArmorItem;
import com.mornfire.ymondf.mc.registry.ModItems;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoArmorRenderer;

public final class ArmorGeoRenderer extends GeoArmorRenderer<MoonArmorItem> {

    private static final float SCALE = 1.02F;

    private static final IClientItemExtensions EXTENSION = new IClientItemExtensions() {
        private final Map<EquipmentSlot, ArmorGeoRenderer> renderers =
                new EnumMap<>(EquipmentSlot.class);

        @Override
        public HumanoidModel<?> getHumanoidArmorModel(LivingEntity entity, ItemStack stack,
                                                      EquipmentSlot slot,
                                                      HumanoidModel<?> original) {

            ArmorGeoRenderer renderer = this.renderers.computeIfAbsent(slot,
                    key -> new ArmorGeoRenderer());
            renderer.prepForRender(entity, stack, slot, original);
            return renderer;
        }
    };

    public ArmorGeoRenderer() {
        super(new Model());
        this.withScale(SCALE);
    }

    public static void register(RegisterClientExtensionsEvent event) {
        event.registerItem(EXTENSION,
                ModItems.MOONPLATE_HELMET.get(), ModItems.MOONPLATE_CHESTPLATE.get(),
                ModItems.MOONPLATE_LEGGINGS.get(), ModItems.MOONPLATE_BOOTS.get());
    }

    private static final class Model extends GeoModel<MoonArmorItem> {
        private static final ResourceLocation MODEL =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "geo/moonplate.geo.json");
        private static final ResourceLocation TEXTURE =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                        "textures/models/armor/moonplate_geo.png");
        private static final ResourceLocation ANIMATION =
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID,
                        "animations/moonplate.animation.json");

        @Override
        public ResourceLocation getModelResource(MoonArmorItem animatable) {
            return MODEL;
        }

        @Override
        public ResourceLocation getTextureResource(MoonArmorItem animatable) {
            return TEXTURE;
        }

        @Override
        public ResourceLocation getAnimationResource(MoonArmorItem animatable) {
            return ANIMATION;
        }
    }
}
