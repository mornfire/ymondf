package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.combat.WindlessRewards;
import com.mornfire.ymondf.mc.entity.ModWindlessEntities;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.sim.progress.PlayerFlags;
import com.mornfire.ymondf.sim.quest.QuestBoard;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class WindlessEvents {

    public static final int SITE_X = WindlessArena.SITE_X;
    public static final int SITE_Z = WindlessArena.SITE_Z;
    public static final int ARENA_RADIUS = WindlessArena.ARENA_RADIUS;
    public static final int SPREAD_RADIUS = WindlessArena.SPREAD_RADIUS;

    private static final String FLAG_INTRO_READY = "ymondf:windless_intro_ready";

    private static final double INTRO_MARGIN = 14.0D;

    private static final double INTRO_RADIUS_FALLBACK = 48.0D;

    private static final double SPAWN_MARGIN = 8.0D;

    public static int groundY(ServerLevel level) {
        return WindlessArena.groundY(level);
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % 20 != 0) {
            return;
        }
        if (!(player.level() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD) {
            return;
        }
        PlayerFlags flags = StoryProgressFlags.of(player);

        WindlessArena.Spec spec = WindlessArena.spec(level);
        int siteX = spec.siteX();
        int siteZ = spec.siteZ();
        int radius = spec.radius() > 0 ? spec.radius() : ARENA_RADIUS;
        double spawnRadius = radius + SPAWN_MARGIN;

        double introRadius = radius > 0 ? radius + INTRO_MARGIN : INTRO_RADIUS_FALLBACK;
        double dx = player.getX() - siteX;
        double dz = player.getZ() - siteZ;

        if (!flags.has(FLAG_INTRO_READY) && dx * dx + dz * dz < introRadius * introRadius) {
            BlockPos entry = entryPoint(level, siteX, siteZ);
            double ex = player.getX() - entry.getX();
            double ez = player.getZ() - entry.getZ();
            if (ex * ex + ez * ez < introRadius * introRadius) {
                flags.set(FLAG_INTRO_READY, true);
            }
        }
        if (dx * dx + dz * dz > spawnRadius * spawnRadius) {
            return;
        }
        if (!flags.has(WindlessRewards.FLAG_MOON_DONE)
                || flags.has(WindlessRewards.FLAG_WINDLESS_DONE)) {
            return;
        }

        QuestCatalog quests = YmondfMod.services().find(QuestCatalog.class).orElse(null);
        if (quests != null) {
            new QuestBoard(quests, flags).complete("mw_39");
        }
        AABB sweep = new AABB(
                siteX - radius, level.getMinBuildHeight(), siteZ - radius,
                siteX + radius, level.getMaxBuildHeight(), siteZ + radius);
        if (!level.getEntitiesOfClass(WindlessEntity.class, sweep).isEmpty()) {
            return;
        }
        WindlessArena.ensure(level, siteX, siteZ);
        BlockPos spawn = bossSpawn(level, siteX, siteZ);
        WindlessEntity boss = ModWindlessEntities.WINDLESS.get().create(level);
        if (boss == null) {
            return;
        }

        boss.moveTo(spawn.getX() + 0.5D, spawn.getY() + 0.5D, spawn.getZ() + 0.5D,
                spawnYaw(level), 0.0F);

        boss.setArenaY(WindlessArena.groundY(level));
        level.addFreshEntity(boss);
        player.displayClientMessage(Component.translatable("ymondf.windless.site.enter"), false);
        level.playSound(null, player.blockPosition(), SoundEvents.ELYTRA_FLYING,
                SoundSource.AMBIENT, 2.2F, 0.45F);
    }

    private static BlockPos bossSpawn(ServerLevel level, int siteX, int siteZ) {
        try {
            return WindlessArena.bossSpawn(level);
        } catch (RuntimeException ignored) {
            return WindlessArena.spawnPoint(level, siteX, siteZ);
        }
    }

    private static BlockPos entryPoint(ServerLevel level, int siteX, int siteZ) {
        try {
            return WindlessArena.entryPoint(level);
        } catch (RuntimeException ignored) {
            return new BlockPos(siteX, WindlessArena.groundY(level), siteZ);
        }
    }

    private static float spawnYaw(ServerLevel level) {
        try {
            return Mth.wrapDegrees(WindlessArena.entryYaw(level) + 180.0F);
        } catch (RuntimeException ignored) {
            return 0.0F;
        }
    }

    private WindlessEvents() {
    }
}
