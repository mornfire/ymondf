package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;

public class AbyssalGreatswordItem extends Item {
    private static final ResourceLocation DAMAGE_ID =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "greatsword_damage");
    private static final ResourceLocation SPEED_ID =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "greatsword_speed");
    private static final double ATTACK_DAMAGE = 19.0D;
    private static final double ATTACK_SPEED = -3.4D;

    public AbyssalGreatswordItem(Properties properties) {
        super(properties);
    }

    @Override
    public ItemAttributeModifiers getDefaultAttributeModifiers(ItemStack stack) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE,
                        new AttributeModifier(DAMAGE_ID, ATTACK_DAMAGE,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED,
                        new AttributeModifier(SPEED_ID, ATTACK_SPEED,
                                AttributeModifier.Operation.ADD_VALUE),
                        EquipmentSlotGroup.MAINHAND)
                .build();
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ymondf." + RegistryIds.ITEM_ABYSSAL_GREATSWORD)
                .withStyle(ChatFormatting.GRAY));
    }
}
