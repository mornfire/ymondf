package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.content.tape.TapeLanguages;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.net.FragmentOpenPayload;
import com.mornfire.ymondf.mc.net.FragmentRequestPayload;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.sim.archive.PageLedger;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

public class PageItem extends Item {

    public PageItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines,
                                TooltipFlag flag) {
        String seal = stack.get(ModDataComponents.SEALED_FRAGMENT.get());
        if (seal == null) {
            return;
        }
        lines.add(Component.translatable("ymondf.sealed.tooltip", seal.toUpperCase(Locale.ROOT))
                .withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("ymondf.sealed.tooltip.hint")
                .withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.has(ModDataComponents.SEALED_FRAGMENT.get())) {
            if (player instanceof ServerPlayer sealed) {
                sealed.displayClientMessage(Component.translatable("ymondf.sealed.locked"), true);
            }
            return InteractionResultHolder.fail(stack);
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResultHolder.success(stack);
        }

        FragmentLibrary library = YmondfMod.services().get(FragmentLibrary.class);
        Integer number = stack.get(ModDataComponents.FRAGMENT_NUMBER.get());
        if (number == null) {
            FragmentArticle assigned = firstUnarchived(serverPlayer, library);
            if (assigned == null) {
                return InteractionResultHolder.pass(stack);
            }
            number = assigned.number();
            stack.set(ModDataComponents.FRAGMENT_NUMBER.get(), number);
            if (!stack.has(DataComponents.CUSTOM_MODEL_DATA)) {
                stack.set(DataComponents.CUSTOM_MODEL_DATA,
                        new CustomModelData(assigned.texture()));
            }
        } else if (!stack.has(DataComponents.CUSTOM_MODEL_DATA)) {
            FragmentArticle known = library.byNumber(number).orElse(null);
            if (known != null) {
                stack.set(DataComponents.CUSTOM_MODEL_DATA,
                        new CustomModelData(known.texture()));
            }
        }

        int pageNumber = number;
        library.byNumber(pageNumber).ifPresent((FragmentArticle article) -> {
            PacketDistributor.sendToPlayer(serverPlayer, FragmentRequestPayload.open(article, false,
                    TapeLanguages.normalize(serverPlayer.getLanguage())));
            new PageLedger(StoryProgressFlags.of(serverPlayer)).file(article.number());
            stack.shrink(1);
        });
        return InteractionResultHolder.success(stack);
    }

    private static FragmentArticle firstUnarchived(ServerPlayer player, FragmentLibrary library) {
        PageLedger ledger = new PageLedger(StoryProgressFlags.of(player));
        for (FragmentArticle article : library.all()) {
            if (!ledger.archived(article.number())) {
                return article;
            }
        }
        return null;
    }
}
