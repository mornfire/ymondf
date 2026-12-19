package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PreludeAmbience {
    private static final int CHECK_TICKS = 100;

    private static final int RUMBLE_SANITY = 50;
    private static final int RUMBLE_MIN_SECONDS = 30;
    private static final int RUMBLE_MAX_SECONDS = 60;
    private static final float RUMBLE_VOLUME = 0.6F;
    private static final float RUMBLE_PITCH = 0.6F;

    private static final int TINNITUS_SANITY = 25;
    private static final int TINNITUS_MIN_SECONDS = 20;
    private static final int TINNITUS_MAX_SECONDS = 40;
    private static final float TINNITUS_VOLUME = 0.4F;
    private static final float TINNITUS_PITCH = 1.0F;

    private static final ResourceLocation RUMBLE_ID =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_rumble");
    private static final ResourceLocation TINNITUS_ID =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_tinnitus");

    private static final Map<UUID, Integer> NEXT_RUMBLE = new HashMap<>();
    private static final Map<UUID, Integer> NEXT_TINNITUS = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        if (player.tickCount % CHECK_TICKS != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        PlayerFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(ProgressKeys.MUTATION)) {
            return;
        }
        int sanity = flags.counter(ProgressKeys.SANITY);
        int now = player.tickCount;
        if (sanity < RUMBLE_SANITY) {
            schedule(player, now, NEXT_RUMBLE, RUMBLE_MIN_SECONDS, RUMBLE_MAX_SECONDS);
            if (NEXT_RUMBLE.get(player.getUUID()) <= now) {
                play(player, RUMBLE_ID, RUMBLE_VOLUME, RUMBLE_PITCH);
                NEXT_RUMBLE.put(player.getUUID(), now + seconds(
                        player, RUMBLE_MIN_SECONDS, RUMBLE_MAX_SECONDS));
            }
        }
        if (sanity < TINNITUS_SANITY) {
            schedule(player, now, NEXT_TINNITUS, TINNITUS_MIN_SECONDS, TINNITUS_MAX_SECONDS);
            if (NEXT_TINNITUS.get(player.getUUID()) <= now) {
                play(player, TINNITUS_ID, TINNITUS_VOLUME, TINNITUS_PITCH);
                NEXT_TINNITUS.put(player.getUUID(), now + seconds(
                        player, TINNITUS_MIN_SECONDS, TINNITUS_MAX_SECONDS));
            }
        }
    }

    private static void schedule(ServerPlayer player, int now, Map<UUID, Integer> next,
            int minSeconds, int maxSeconds) {
        next.putIfAbsent(player.getUUID(), now + seconds(player, minSeconds, maxSeconds));
    }

    private static int seconds(ServerPlayer player, int min, int max) {
        return 20 * (min + player.getRandom().nextInt(max - min + 1));
    }

    private static void play(ServerPlayer player, ResourceLocation id, float volume, float pitch) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        if (sound == null) {
            return;
        }
        player.playNotifySound(sound, SoundSource.AMBIENT, volume, pitch);
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID id = event.getEntity().getUUID();
        NEXT_RUMBLE.remove(id);
        NEXT_TINNITUS.remove(id);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        NEXT_RUMBLE.clear();
        NEXT_TINNITUS.clear();
    }

    private PreludeAmbience() {
    }
}
