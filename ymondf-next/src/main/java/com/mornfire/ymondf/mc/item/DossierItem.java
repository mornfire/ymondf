package com.mornfire.ymondf.mc.item;

import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.archive.DossierArchive;
import com.mornfire.ymondf.mc.entity.ShellEntity;
import com.mornfire.ymondf.mc.fragment.FragmentActions;
import com.mornfire.ymondf.mc.net.DossierOpenPayload;
import com.mornfire.ymondf.mc.net.DossierService;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public class DossierItem extends Item {

    public DossierItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.ymondf." + RegistryIds.ITEM_DOSSIER)
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }
        if (StoryProgress.of(serverPlayer).hasFlag(ShellEntity.FLAG_STOLEN)) {
            serverPlayer.displayClientMessage(
                    Component.translatable("ymondf.dossier.stolen"), true);
            return InteractionResultHolder.fail(stack);
        }
        FragmentActions.onDossierOpened(serverPlayer);
        serverPlayer.playNotifySound(
                com.mornfire.ymondf.mc.registry.ModSounds.event("dossier.open"),
                net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
        DossierService.View view = YmondfMod.services().get(DossierArchive.class).view(serverPlayer);
        PacketDistributor.sendToPlayer(serverPlayer,
                new DossierOpenPayload(view.pages(), view.collected(), view.canConfirm()));
        return InteractionResultHolder.success(stack);
    }
}
