package com.mornfire.ymondf.mc.prelude;

import com.mojang.brigadier.context.CommandContext;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class PreludeCommands {
    private static final String[] FLAGS = {
        DossierLedger.FLAG_GRANTED,
        DossierLedger.FLAG_CONFIRMED,
        DossierLedger.FLAG_CHECKPOINT,
        AltarEvents.FLAG_ALTAR_OPEN,
        AltarEvents.FLAG_ARRIVED,
        AltarEvents.FLAG_DIM,
        AltarEvents.FLAG_LAUNCHING,
        DreamSequence.FLAG_DREAM_DONE,
        "ymondf:prelude_page_110",
        ProgressKeys.PROLOGUE_READ,
        ProgressKeys.PAGE_BASE_INIT,
        ProgressKeys.MUTATION,
    };

    public static int reset(CommandContext<CommandSourceStack> context) {
        ServerPlayer player = context.getSource().getPlayer();
        if (player == null) {
            context.getSource().sendFailure(Component.translatable("ymondf.prelude.reset.fail"));
            return 0;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        for (String flag : FLAGS) {
            flags.set(flag, false);
        }
        flags.setCounter(ProgressKeys.PROLOGUE_DAY, 0);
        flags.setCounter(ProgressKeys.PAGES, 0);
        flags.setCounter(ProgressKeys.PAGE_BASELINE, 0);
        flags.setCounter(ProgressKeys.SANITY, 100);
        DreamSequence.forget(player);
        removeDossier(player);
        player.inventoryMenu.broadcastChanges();
        context.getSource().sendSuccess(
                () -> Component.translatable("ymondf.prelude.reset.done"), true);
        return 1;
    }

    private static void removeDossier(ServerPlayer player) {
        var inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (inventory.getItem(slot).is(ModItems.DOSSIER.get())) {
                inventory.setItem(slot, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }
    }

    private PreludeCommands() {
    }
}
