package com.mornfire.ymondf.mc.registry;

import com.mornfire.ymondf.core.ModId;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModArmorMaterial {
    public static final DeferredRegister<ArmorMaterial> MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, ModId.MOD_ID);

    private static final int HELMET_DEFENSE = 3;
    private static final int CHESTPLATE_DEFENSE = 8;
    private static final int LEGGINGS_DEFENSE = 6;
    private static final int BOOTS_DEFENSE = 3;
    private static final int ENCHANTMENT_VALUE = 15;
    private static final float TOUGHNESS = 2.0F;
    private static final float KNOCKBACK_RESISTANCE = 0.0F;

    public static final int DURABILITY_MULTIPLIER = 40;

    private static final ResourceLocation LAYER_TEXTURE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "moonplate");

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> MOONPLATE =
            MATERIALS.register(RegistryIds.ARMOR_MATERIAL_MOONPLATE, () -> new ArmorMaterial(
                    Map.of(
                            ArmorItem.Type.HELMET, HELMET_DEFENSE,
                            ArmorItem.Type.CHESTPLATE, CHESTPLATE_DEFENSE,
                            ArmorItem.Type.LEGGINGS, LEGGINGS_DEFENSE,
                            ArmorItem.Type.BOOTS, BOOTS_DEFENSE),
                    ENCHANTMENT_VALUE,
                    SoundEvents.ARMOR_EQUIP_NETHERITE,
                    () -> Ingredient.of(ModItems.MOON_SHARD.get()),
                    List.of(new ArmorMaterial.Layer(LAYER_TEXTURE)),
                    TOUGHNESS,
                    KNOCKBACK_RESISTANCE));

    private ModArmorMaterial() {
    }
}
