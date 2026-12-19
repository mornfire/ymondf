package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.content.archive.CredentialSegments;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * One physical piece of the dossier credential, dropped by a specific elite.
 *
 * <p>The item itself carries no data: which segment it stands for is fixed by the registry
 * entry, so the item can be shown, stored and transferred like any other stack.</p>
 */
public class KeyPartItem extends Item {

    private final CredentialSegments.Part part;

    public KeyPartItem(CredentialSegments.Part part, Properties properties) {
        super(properties);
        this.part = part;
    }

    public CredentialSegments.Part part() {
        return part;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context,
                                List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("ymondf.item.key_part.hint")
                .withStyle(ChatFormatting.GRAY));
    }
}
