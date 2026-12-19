package com.mornfire.ymondf.mc.item;

import com.mornfire.ymondf.mc.entity.MoonEntity;
import com.mornfire.ymondf.mc.entity.ModArenaEntities;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public final class MoonPhaseSummon {
    private static final float SOUND_VOLUME = 0.9F;
    private static final float SOUND_PITCH = 0.7F;
    private static final int PARTICLE_COUNT = 24;
    private static final double PARTICLE_SPREAD = 0.35D;

    public static boolean summon(ServerPlayer player) {
        ServerLevel arena = player.server.getLevel(ArenaBuilder.KEY);
        if (arena == null) {
            return false;
        }
        MoonEntity existing = MoonEntity.active(arena);
        if (existing != null && !existing.isDefeated()) {
            player.displayClientMessage(Component.translatable("ymondf.moon_ally.exists"), true);
            return false;
        }
        MoonEntity moon = ModArenaEntities.MOON.get().create(arena);
        if (moon == null) {
            return false;
        }
        moon.moveTo(ArenaBuilder.MOON_X + 0.5D, ArenaBuilder.MOON_Y + 0.5D,
                ArenaBuilder.MOON_Z + 0.5D, 0.0F, 0.0F);
        if (!player.level().equals(arena)) {
            player.teleportTo(arena, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y,
                    ArenaBuilder.CENTER.z, player.getYRot(), player.getXRot());
        }
        arena.addFreshEntity(moon);
        arena.playSound(null, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z,
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, SOUND_VOLUME, SOUND_PITCH);
        arena.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y + 1.0D, ArenaBuilder.CENTER.z,
                PARTICLE_COUNT, PARTICLE_SPREAD, PARTICLE_SPREAD, PARTICLE_SPREAD, 0.01D);
        return true;
    }

    private MoonPhaseSummon() {
    }
}
