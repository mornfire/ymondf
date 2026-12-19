package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.entity.MoonEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class ArenaEvents {

    static final AABB SWEEP = new AABB(-140.0D, 60.0D, -48.0D, 48.0D, 200.0D, 48.0D);

    private static final int CLEANUP_INTERVAL = 100;

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!isArenaDimension(level)) {
            return;
        }
        ChunkPos pos = event.getChunk().getPos();
        YmondfMod.services().get(TickScheduler.class).after(1, () -> {
            if (level.getChunkSource().getChunkNow(pos.x, pos.z) != null) {
                ArenaBuilder.padVoidChunk(level, pos);
                ArenaBuilder.buildChunk(level, pos);
            }
        });
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 5 != 0) {
            return;
        }
        if (!isArenaDimension(player.serverLevel())) {
            return;
        }

        if (player.getY() < ArenaBuilder.SURFACE_Y - 8.0D) {
            player.teleportTo(ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z);
            player.playNotifySound(SoundEvents.ENDER_PEARL_THROW, SoundSource.PLAYERS, 1.0F, 0.6F);
            player.displayClientMessage(Component.translatable("ymondf.arena.ledge"), true);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % CLEANUP_INTERVAL != 0) {
            return;
        }
        ServerLevel arena = event.getServer().getLevel(ArenaBuilder.KEY);
        if (arena != null) {
            cleanupDefeatedMoons(arena);
        }
    }

    public static void cleanupDefeatedMoons(ServerLevel level) {
        if (level == null || !isArenaDimension(level)) {
            return;
        }
        List<MoonEntity> moons = level.getEntitiesOfClass(MoonEntity.class, SWEEP);
        for (MoonEntity moon : moons) {
            if (moon.isDefeated() && !moon.isDying() && moon.avatarSpawned()) {
                moon.discard();
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        YmondfMod.services().get(TickScheduler.class).clear();
    }

    private static boolean isArenaDimension(ServerLevel level) {
        return level.dimension().location().equals(ArenaBuilder.DIMENSION);
    }

    private ArenaEvents() {
    }
}
