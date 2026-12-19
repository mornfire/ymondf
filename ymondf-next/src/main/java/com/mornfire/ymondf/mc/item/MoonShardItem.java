package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.mc.registry.RegistryIds;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public class MoonShardItem extends Item {

    private static final int TOOLTIP_COLOR = 0x8A8378;

    public MoonShardItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ymondf." + RegistryIds.ITEM_MOON_SHARD)
                .withStyle(style -> style.withColor(TOOLTIP_COLOR)));
    }
}
