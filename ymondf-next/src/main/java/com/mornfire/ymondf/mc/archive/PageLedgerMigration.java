package com.mornfire.ymondf.mc.archive;

import com.mornfire.ymondf.content.archive.DossierData;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.prelude.DossierLedger;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.sim.archive.PageLedger;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PageLedgerMigration {
    public static final String FLAG_MIGRATED = "ymondf:archive_migrated";
    private static final int MIN_NUMBER = 1;
    private static final int MAX_NUMBER = 999;
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);

    @SubscribeEvent
    public static void onPlayerLoggedIn(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (flags.has(FLAG_MIGRATED)) {
            return;
        }
        int slot = DossierLedger.findDossier(player);
        if (slot < 0) {

            return;
        }
        ItemStack stack = player.getInventory().getItem(slot);
        DossierData data = stack.getOrDefault(ModDataComponents.DOSSIER.get(),
                new DossierData(false, false, java.util.List.of()));
        PageLedger ledger = new PageLedger(flags);
        int written = 0;
        for (int number : data.fragments()) {
            if (number < MIN_NUMBER || number > MAX_NUMBER) {
                continue;
            }
            if (ledger.file(number)) {
                written++;
            }
        }
        flags.set(FLAG_MIGRATED, true);
        if (written > 0) {
            LOG.info("[ymondf] archive migration: {} page(s) copied into page flags", written);
        }
    }

    private PageLedgerMigration() {
    }
}
