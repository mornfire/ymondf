package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.mc.registry.ModSounds;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 终局回执：壳死后掉落的实体页，逐行印出五段密钥与核对网址。
 */
public class ReceiptPageItem extends Item {
    private static final String[] SEGMENTS = {
            "ymondf.cine.cine_receipt.seg.1",
            "ymondf.cine.cine_receipt.seg.2",
            "ymondf.cine.cine_receipt.seg.3",
            "ymondf.cine.cine_receipt.seg.4",
            "ymondf.cine.cine_receipt.seg.5"
    };
    private static final String URL = "mornfire.github.io/ymondf/k";

    public ReceiptPageItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ymondf." + RegistryIds.ITEM_RECEIPT_PAGE)
                .withStyle(ChatFormatting.GRAY));
        for (String segment : SEGMENTS) {
            lines.add(Component.translatable(segment).withStyle(ChatFormatting.GOLD));
        }
        lines.add(Component.translatable("ymondf.dossier.receipt.url", URL)
                .withStyle(ChatFormatting.AQUA));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.playNotifySound(ModSounds.event("receipt.print"),
                    SoundSource.PLAYERS, 1.0F, 1.0F);
            for (String segment : SEGMENTS) {
                serverPlayer.sendSystemMessage(Component.translatable(segment));
            }
            serverPlayer.sendSystemMessage(
                    Component.translatable("ymondf.dossier.receipt.url", URL));
        }
        return InteractionResultHolder.success(stack);
    }
}
