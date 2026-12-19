package com.mornfire.ymondf.mc.registry;

import com.mornfire.ymondf.content.archive.CredentialSegments;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.item.AbyssalGreatswordItem;
import com.mornfire.ymondf.mc.item.DossierItem;
import com.mornfire.ymondf.mc.item.KeyPartItem;
import com.mornfire.ymondf.mc.item.MoonArmorItem;
import com.mornfire.ymondf.mc.item.MoonPhaseDiscItem;
import com.mornfire.ymondf.mc.item.MoonShardItem;
import com.mornfire.ymondf.mc.item.PageItem;
import com.mornfire.ymondf.mc.item.ReceiptPageItem;
import com.mornfire.ymondf.mc.item.StillwindBeadItem;
import com.mornfire.ymondf.mc.item.WindVaneItem;
import java.util.function.Function;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ModId.MOD_ID);

    public static final DeferredItem<Item> DOSSIER = register(RegistryIds.ITEM_DOSSIER, DossierItem::new,
            new Item.Properties().stacksTo(1).fireResistant());
    public static final DeferredItem<Item> FRAGMENT = register(RegistryIds.ITEM_FRAGMENT, PageItem::new,
            new Item.Properties().stacksTo(1));
    public static final DeferredItem<KeyPartItem> KEY_PART_MOON = registerKeyPart(
            RegistryIds.ITEM_KEY_PART_MOON, "moon");
    public static final DeferredItem<KeyPartItem> KEY_PART_GATEKEEPER = registerKeyPart(
            RegistryIds.ITEM_KEY_PART_GATEKEEPER, "gatekeeper");
    public static final DeferredItem<KeyPartItem> KEY_PART_HERALD = registerKeyPart(
            RegistryIds.ITEM_KEY_PART_HERALD, "herald");
    public static final DeferredItem<KeyPartItem> KEY_PART_NAMER = registerKeyPart(
            RegistryIds.ITEM_KEY_PART_NAMER, "namer");
    public static final DeferredItem<KeyPartItem> KEY_PART_WINDLESS = registerKeyPart(
            RegistryIds.ITEM_KEY_PART_WINDLESS, "windless");
    public static final DeferredItem<Item> MOON_PHASE_DISC = register(RegistryIds.ITEM_MOON_PHASE_DISC,
            MoonPhaseDiscItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> MOON_SHARD = register(RegistryIds.ITEM_MOON_SHARD,
            MoonShardItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> WIND_VANE = register(RegistryIds.ITEM_WIND_VANE,
            WindVaneItem::new, new Item.Properties());
    public static final DeferredItem<Item> RECEIPT_PAGE = register(RegistryIds.ITEM_RECEIPT_PAGE,
            ReceiptPageItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> WINDLESS_BEAD = register(RegistryIds.ITEM_WINDLESS_BEAD,
            StillwindBeadItem::new, new Item.Properties());
    public static final DeferredItem<Item> ABYSSAL_GREATSWORD = register(RegistryIds.ITEM_ABYSSAL_GREATSWORD,
            AbyssalGreatswordItem::new,
            new Item.Properties().stacksTo(1).fireResistant().durability(3000));

    public static final DeferredItem<MoonArmorItem> MOONPLATE_HELMET =
            registerArmor(RegistryIds.ITEM_MOONPLATE_HELMET, ArmorItem.Type.HELMET);
    public static final DeferredItem<MoonArmorItem> MOONPLATE_CHESTPLATE =
            registerArmor(RegistryIds.ITEM_MOONPLATE_CHESTPLATE, ArmorItem.Type.CHESTPLATE);
    public static final DeferredItem<MoonArmorItem> MOONPLATE_LEGGINGS =
            registerArmor(RegistryIds.ITEM_MOONPLATE_LEGGINGS, ArmorItem.Type.LEGGINGS);
    public static final DeferredItem<MoonArmorItem> MOONPLATE_BOOTS =
            registerArmor(RegistryIds.ITEM_MOONPLATE_BOOTS, ArmorItem.Type.BOOTS);

    private static DeferredItem<Item> register(String name, Function<Item.Properties, Item> factory,
                                               Item.Properties properties) {
        return ITEMS.registerItem(name, factory, properties);
    }

    private static DeferredItem<KeyPartItem> registerKeyPart(String name, String partId) {
        CredentialSegments.Part part = CredentialSegments.byId(partId)
                .orElseThrow(() -> new IllegalStateException("unknown credential segment: " + partId));
        return ITEMS.registerItem(name, properties -> new KeyPartItem(part, properties),
                new Item.Properties().stacksTo(1));
    }

    private static DeferredItem<MoonArmorItem> registerArmor(String name, ArmorItem.Type type) {
        return ITEMS.registerItem(name,
                properties -> new MoonArmorItem(ModArmorMaterial.MOONPLATE, type,
                        properties.durability(
                                type.getDurability(ModArmorMaterial.DURABILITY_MULTIPLIER))),
                new Item.Properties());
    }

    private ModItems() {
    }
}
