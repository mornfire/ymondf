package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.content.fragment.FragmentArticle;
import com.mornfire.ymondf.content.fragment.FragmentLibrary;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.archive.ReceptionSites;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.archive.ConfirmRule;
import com.mornfire.ymondf.sim.archive.PageLedger;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

public final class DossierLedger {
    public static final String FLAG_GRANTED = ConfirmRule.FLAG_GRANTED;

    public static final String FLAG_CONFIRMED = "ymondf:receiver_confirmed";
    public static final String FLAG_CHECKPOINT = "ymondf:checkpoint_one_unlocked";

    public static boolean granted(ServerPlayer player) {
        return StoryProgressFlags.of(player).has(FLAG_GRANTED);
    }

    public static boolean grant(ServerPlayer player, BlockPos anchor) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (flags.has(FLAG_GRANTED)) {
            refresh(player, flags);
            return false;
        }
        int existing = findDossier(player);
        if (existing >= 0) {

            flags.set(FLAG_GRANTED, true);
            refresh(player, flags);
            return false;
        }
        ReceptionSites.write(flags, anchor);
        flags.set(FLAG_GRANTED, true);
        ItemStack stack = new ItemStack(ModItems.DOSSIER.get());
        stack.set(ModDataComponents.DOSSIER.get(), data(flags, empty()));
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        return true;
    }

    public static boolean reissue(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(FLAG_GRANTED)) {
            return false;
        }
        if (findDossier(player) >= 0) {
            refresh(player, flags);
            return false;
        }
        ItemStack stack = new ItemStack(ModItems.DOSSIER.get());
        stack.set(ModDataComponents.DOSSIER.get(), data(flags, empty()));
        if (!player.getInventory().add(stack)) {
            player.drop(stack, false);
        }
        return true;
    }

    public static void refresh(ServerPlayer player, PlayerFlags flags) {
        int slot = findDossier(player);
        if (slot < 0) {
            return;
        }
        ItemStack stack = player.getInventory().getItem(slot);
        DossierData current = stack.getOrDefault(ModDataComponents.DOSSIER.get(), empty());
        stack.set(ModDataComponents.DOSSIER.get(), data(flags, current));
        player.inventoryMenu.broadcastChanges();
    }

    private static DossierData data(PlayerFlags flags, DossierData current) {
        List<Integer> archived = new ArrayList<>(current.fragments());
        PageLedger ledger = new PageLedger(flags);
        FragmentLibrary library = YmondfMod.services().find(FragmentLibrary.class).orElse(null);
        if (library != null) {
            for (FragmentArticle article : library.all()) {
                if (ledger.archived(article.number()) && !archived.contains(article.number())) {
                    archived.add(article.number());
                }
            }
        }
        archived.sort(Integer::compareTo);
        return new DossierData(current.confirmed() || flags.has(FLAG_CONFIRMED),
                current.checkpoint() || flags.has(FLAG_CHECKPOINT), List.copyOf(archived));
    }

    private static DossierData empty() {
        return new DossierData(false, false, List.of());
    }

    public static int findDossier(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(ModItems.DOSSIER.get())) {
                return slot;
            }
        }
        return -1;
    }

    private DossierLedger() {
    }
}
