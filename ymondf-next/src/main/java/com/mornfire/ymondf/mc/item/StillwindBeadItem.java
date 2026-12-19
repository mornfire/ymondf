package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public class StillwindBeadItem extends Item {
    private static final int STILL_TICKS = 120;
    private static final int COOLDOWN_TICKS = 400;
    private static final float SOUND_VOLUME = 1.0F;
    private static final float SOUND_PITCH = 1.4F;
    public static final String KEY_STILL = ModId.MOD_ID + ":stillwind_until";

    public StillwindBeadItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ymondf." + RegistryIds.ITEM_WINDLESS_BEAD)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer server) {
            long now = level.getGameTime();
            long until = server.getPersistentData().getLong(KEY_STILL);
            if (now < until) {
                server.displayClientMessage(Component.translatable("ymondf.windless_bead.use"), true);
                return InteractionResultHolder.success(stack);
            }
            server.getPersistentData().putLong(KEY_STILL, now + STILL_TICKS);
            server.displayClientMessage(Component.translatable("ymondf.windless_bead.use"), true);
            level.playSound(null, player.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                    SoundSource.PLAYERS, SOUND_VOLUME, SOUND_PITCH);
            player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
        }
        return InteractionResultHolder.success(stack);
    }

    public static boolean stilled(Player player) {
        return player.getPersistentData().getLong(KEY_STILL) > player.level().getGameTime();
    }
}
