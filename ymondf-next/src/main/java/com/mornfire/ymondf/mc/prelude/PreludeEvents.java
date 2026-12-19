package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.net.DossierService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PreludeEvents {

    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        BlockState state = level.getBlockState(event.getPos());
        if (state.getBlock() instanceof BedBlock) {

            if (DreamSequence.inDream(player)) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }

            if (DreamSequence.begin(player, event.getPos())) {
                event.setCancellationResult(InteractionResult.SUCCESS);
                event.setCanceled(true);
                return;
            }

            if (DossierService.Holder.available()) {
                DossierService.Holder.confirm(player, event.getPos());
            }
            return;
        }
        if (state.is(Blocks.LECTERN) && state.getValue(LecternBlock.HAS_BOOK)
                && DreamSequence.takeBook(player, level, event.getPos())) {
            event.setCancellationResult(InteractionResult.SUCCESS);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onCanSleep(CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        if (DreamSequence.inDream(player)) {
            event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
            return;
        }
        if (!(player.level() instanceof ServerLevel level)) {
            return;
        }
        if (DreamSequence.begin(player, player.blockPosition())) {
            event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        }
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DreamSequence.forget(player);
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            DreamSequence.forget(player);
        }
    }

    private PreludeEvents() {
    }
}
