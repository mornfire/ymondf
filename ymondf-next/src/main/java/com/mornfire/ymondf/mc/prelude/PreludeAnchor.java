package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.archive.ReceptionSites;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PreludeAnchor {

    public record Reception(BlockPos pos) {
    }

    public static boolean granted(ServerPlayer player) {
        return DossierLedger.granted(player);
    }

    public static Reception reception(ServerPlayer player) {
        return new Reception(ReceptionSites.getOrNull(StoryProgressFlags.of(player)));
    }

    @SubscribeEvent
    public static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !granted(player)) {
            return;
        }

        event.getDrops().removeIf(drop -> drop.getItem().is(ModItems.DOSSIER.get()));
    }

    @SubscribeEvent
    public static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DossierLedger.reissue(player);
        }
    }

    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DossierLedger.reissue(player);
        }
    }

    private PreludeAnchor() {
    }
}
