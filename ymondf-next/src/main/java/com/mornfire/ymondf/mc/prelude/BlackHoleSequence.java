package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.entity.AvatarFxEntity;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import com.mornfire.ymondf.mc.world.MoonAvatarRitual;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ServerLevelData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class BlackHoleSequence {

    private static final double PULL_RADIUS = 12.0D;

    private static final int PULL_TICKS = 60;

    private static final double PULL_STRENGTH = 0.15D;

    private static final int THUNDER_TICKS = 1200;

    private static final int FX_LIFE = 120;

    private static final int[] THUNDER_CLAPS = {18, 44};

    private static final int HOLE_COLOR = 0x2A0B45;
    private static final int FIELD_COLOR = 0x12081F;

    private static final Logger LOGGER = LoggerFactory.getLogger(ModId.MOD_ID);

    private static final Set<ResourceKey<Level>> ACTIVE = new HashSet<>();

    private static Consumer<ServerLevel> arrival = MoonAvatarRitual::forceDescent;

    public static void setArrival(Consumer<ServerLevel> hook) {
        arrival = hook == null ? MoonAvatarRitual::forceDescent : hook;
    }

    public static boolean start(ServerPlayer player, BlockPos lodestone) {
        ServerLevel level = player.serverLevel();
        ResourceKey<Level> dimension = level.dimension();
        if (ACTIVE.contains(dimension)) {
            return false;
        }
        ServerLevel arena = level.getServer() == null ? null
                : level.getServer().getLevel(ArenaBuilder.KEY);
        if (arena == null) {
            LOGGER.error("[ymondf] altar opened but arena dimension {} is not registered",
                    ArenaBuilder.DIMENSION);
            return false;
        }
        ACTIVE.add(dimension);

        arena.getChunk(0, 0);
        arena.setChunkForced(0, 0, true);

        StoryProgressFlags.of(player).set(AltarEvents.FLAG_ALTAR_OPEN, true);

        WeatherSnapshot weather = snapshotWeather(level);
        level.setWeatherParameters(0, THUNDER_TICKS, false, true);
        TickScheduler scheduler = YmondfMod.services().get(TickScheduler.class);
        scheduler.after(THUNDER_TICKS - 2, () -> restoreWeather(level, weather));

        Vec3 center = Vec3.atCenterOf(lodestone);
        spawnBlackHole(level, center);
        rumble(level, center, 4.0F, 0.65F);
        for (int delay : THUNDER_CLAPS) {
            scheduler.after(delay, () -> thunder(level, center));
        }

        pull(level, center, PULL_TICKS);
        scheduler.after(PULL_TICKS, () -> open(level, arena, player, center));
        return true;
    }

    private static void rumble(ServerLevel level, Vec3 center, float volume, float pitch) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT
                .getOptional(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_rumble"))
                .orElse(null);
        if (sound != null) {
            level.playSound(null, center.x, center.y + 2.0D, center.z, sound,
                    SoundSource.AMBIENT, volume, pitch);
        }
    }

    private static void thunder(ServerLevel level, Vec3 center) {
        level.playSound(null, center.x, center.y + 8.0D, center.z,
                SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.WEATHER, 8.0F, 0.7F);
    }

    private record WeatherSnapshot(boolean raining, boolean thundering,
                                   int rainTime, int thunderTime, int clearWeatherTime) {
    }

    private static WeatherSnapshot snapshotWeather(ServerLevel level) {
        ServerLevelData data = (ServerLevelData) level.getLevelData();
        return new WeatherSnapshot(level.isRaining(), level.isThundering(),
                data.getRainTime(), data.getThunderTime(), data.getClearWeatherTime());
    }

    private static void restoreWeather(ServerLevel level, WeatherSnapshot snapshot) {
        ServerLevelData data = (ServerLevelData) level.getLevelData();
        data.setClearWeatherTime(snapshot.clearWeatherTime());
        data.setRainTime(snapshot.rainTime());
        data.setThunderTime(snapshot.thunderTime());
        data.setRaining(snapshot.raining());
        data.setThundering(snapshot.thundering());
    }

    private static void spawnBlackHole(ServerLevel level, Vec3 center) {
        AvatarFxEntity hole = AvatarFxEntity.spawn(level, AvatarFxEntity.PILLAR,
                center.add(0.0D, 1.0D, 0.0D));
        if (hole != null) {
            hole.setColor(HOLE_COLOR).setRadius(2.8F).setMaxAge(FX_LIFE)
                    .setActive(0, 0).setDamage(0.0F);
        }
        AvatarFxEntity field = AvatarFxEntity.spawn(level, AvatarFxEntity.VORTEX,
                center.add(0.0D, 1.05D, 0.0D));
        if (field != null) {

            field.setColor(FIELD_COLOR).setRadius((float) PULL_RADIUS).setMaxAge(FX_LIFE)
                    .setActive(0, 0).setDamage(0.0F);
        }
    }

    private static void pull(ServerLevel level, Vec3 center, int remaining) {
        if (remaining <= 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            Vec3 to = center.add(0.0D, 1.0D, 0.0D).subtract(player.position());
            if (to.lengthSqr() > PULL_RADIUS * PULL_RADIUS) {
                continue;
            }
            Vec3 flat = new Vec3(to.x, 0.0D, to.z);
            if (flat.lengthSqr() < 1.0E-4D) {
                continue;
            }
            player.setDeltaMovement(player.getDeltaMovement()
                    .add(flat.normalize().scale(PULL_STRENGTH)));
            player.hurtMarked = true;
            player.resetFallDistance();
        }
        YmondfMod.services().get(TickScheduler.class)
                .after(1, () -> pull(level, center, remaining - 1));
    }

    private static void open(ServerLevel level, ServerLevel arena, ServerPlayer caster, Vec3 center) {
        ResourceKey<Level> dimension = level.dimension();
        try {
            rumble(level, center, 4.0F, 0.5F);
            List<ServerPlayer> taken = new ArrayList<>();
            for (ServerPlayer player : level.players()) {
                if (player.isSpectator()) {
                    continue;
                }
                if (player.position().distanceToSqr(center) > PULL_RADIUS * PULL_RADIUS) {
                    continue;
                }
                taken.add(player);
            }
            if (taken.isEmpty() && caster.level() == level && !caster.hasDisconnected()) {

                taken.add(caster);
            }
            for (ServerPlayer player : taken) {
                StoryProgressFlags flags = StoryProgressFlags.of(player);
                flags.set(AltarEvents.FLAG_ALTAR_OPEN, true);
                AltarEvents.clearLaunching(player);
                flags.set(AltarEvents.FLAG_ARRIVED, true);
                player.teleportTo(arena, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y,
                        ArenaBuilder.CENTER.z, 180.0F, 0.0F);
                player.setDeltaMovement(Vec3.ZERO);
                player.hurtMarked = true;
                player.resetFallDistance();
            }

            AltarEvents.clearLaunching(caster);
            if (!taken.isEmpty()) {
                arrival.accept(arena);
            }
            LOGGER.info("[ymondf] black hole opened, {} player(s) pulled into the arena", taken.size());
        } finally {
            ACTIVE.remove(dimension);

            arena.setChunkForced(0, 0, false);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        for (ServerLevel level : event.getServer().getAllLevels()) {
            level.setChunkForced(0, 0, false);
        }
    }

    private BlackHoleSequence() {
    }
}
