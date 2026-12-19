package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.ModPreludeEntities;
import com.mornfire.ymondf.mc.entity.PhantomEchoEntity;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class PhantomEchoSpawner {
    private static final String PLAYED_COUNTER = "ymondf:prelude_played";
    private static final String ANOMALY_FLAG = "ymondf:prelude_anomaly";

    private static final int SETTLE_TICKS = 20;
    private static final int ANOMALY_SECONDS = 180;
    private static final int ROLL_MIN_SECONDS = 40;
    private static final int ROLL_MAX_SECONDS = 90;
    private static final float ROLL_CHANCE = 0.25F;
    private static final int MAX_ECHOES = 2;
    private static final double ECHO_NEAR = 24.0D;
    private static final double ECHO_MIN_RADIUS = 8.0D;
    private static final double ECHO_MAX_RADIUS = 16.0D;
    private static final int ECHO_MIN_LIFE = 60;
    private static final int ECHO_MAX_LIFE = 100;

    private static final Map<UUID, Integer> NEXT_ROLL = new HashMap<>();

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        ServerLevel level = player.serverLevel();

        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        if (player.tickCount % SETTLE_TICKS != 0) {
            return;
        }
        PlayerFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(ANOMALY_FLAG)) {
            flags.addCounter(PLAYED_COUNTER, 1);
            if (flags.counter(PLAYED_COUNTER) >= ANOMALY_SECONDS) {
                flags.set(ANOMALY_FLAG, true);
                NEXT_ROLL.put(player.getUUID(), rollDelay(player));
            }
            return;
        }
        Integer countdown = NEXT_ROLL.get(player.getUUID());
        if (countdown == null) {
            NEXT_ROLL.put(player.getUUID(), rollDelay(player));
            return;
        }
        if (countdown > 0) {
            NEXT_ROLL.put(player.getUUID(), countdown - 1);
            return;
        }
        NEXT_ROLL.put(player.getUUID(), rollDelay(player));
        if (player.getRandom().nextFloat() < ROLL_CHANCE) {
            spawnEcho(player, level);
        }
    }

    private static int rollDelay(ServerPlayer player) {
        return ROLL_MIN_SECONDS + player.getRandom().nextInt(ROLL_MAX_SECONDS - ROLL_MIN_SECONDS + 1);
    }

    private static void spawnEcho(ServerPlayer player, ServerLevel level) {
        List<PhantomEchoEntity> nearby =
                level.getEntitiesOfClass(PhantomEchoEntity.class, player.getBoundingBox().inflate(ECHO_NEAR));
        if (nearby.size() >= MAX_ECHOES) {
            return;
        }
        int wanted = 1 + player.getRandom().nextInt(2);
        int spawned = 0;
        for (int index = 0; index < wanted; index++) {
            if (nearby.size() + spawned >= MAX_ECHOES) {
                break;
            }
            double angle = player.getRandom().nextDouble() * Math.PI * 2.0D;
            double radius = ECHO_MIN_RADIUS
                    + player.getRandom().nextDouble() * (ECHO_MAX_RADIUS - ECHO_MIN_RADIUS);
            int x = Mth.floor(player.getX() + Math.cos(angle) * radius);
            int z = Mth.floor(player.getZ() + Math.sin(angle) * radius);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (y <= level.getMinBuildHeight() + 1 || y >= level.getMaxBuildHeight() - 2) {
                continue;
            }
            PhantomEchoEntity echo = new PhantomEchoEntity(ModPreludeEntities.PHANTOM_ECHO.get(), level);
            echo.setPos(x + 0.5D, y, z + 0.5D);
            echo.setVariant(player.getRandom().nextBoolean()
                    ? PhantomEchoEntity.VARIANT_PLAYER
                    : PhantomEchoEntity.VARIANT_MONSTER);
            echo.setLife(ECHO_MIN_LIFE
                    + player.getRandom().nextInt(ECHO_MAX_LIFE - ECHO_MIN_LIFE + 1));

            double driftAngle = player.getRandom().nextDouble() * Math.PI * 2.0D;
            echo.setDrift(new Vec3(Math.cos(driftAngle) * 0.02D, 0.0D, Math.sin(driftAngle) * 0.02D));
            level.addFreshEntity(echo);
            spawned++;
        }
        if (spawned == 0) {
            return;
        }

        SoundEvent cue = BuiltInRegistries.SOUND_EVENT.get(
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_tinnitus"));
        if (cue == null) {
            cue = SoundEvents.AMETHYST_BLOCK_CHIME;
        }
        player.playNotifySound(cue, SoundSource.AMBIENT,
                0.5F + player.getRandom().nextFloat() * 0.2F,
                0.9F + player.getRandom().nextFloat() * 0.15F);
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        NEXT_ROLL.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        NEXT_ROLL.clear();
    }

    private PhantomEchoSpawner() {
    }
}
