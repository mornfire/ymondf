package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PrologueCheckpoint {

    private static final int INTERVAL = 20;

    public static boolean check(ServerPlayer player) {
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(ProgressKeys.PROLOGUE_READ) || flags.has(DossierLedger.FLAG_CHECKPOINT)) {
            return false;
        }
        long day = player.serverLevel().getDayTime() / 24000L;
        if (day <= flags.counter(ProgressKeys.PROLOGUE_DAY)) {
            return false;
        }
        if (!flags.claim(DossierLedger.FLAG_CHECKPOINT)) {
            return false;
        }

        DossierLedger.refresh(player, flags);
        return true;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % INTERVAL != 0) {
            return;
        }
        check(player);
    }

    private PrologueCheckpoint() {
    }
}
