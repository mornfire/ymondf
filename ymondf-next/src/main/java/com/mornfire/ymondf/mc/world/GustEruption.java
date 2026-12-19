package com.mornfire.ymondf.mc.world;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.TrueDamage;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class GustEruption {

    public static final int CYCLE_TICKS = 180;

    public static final int WARN_TICKS = 40;

    public static final int MIN_SPACING_TICKS = 20;

    public static final float DAMAGE = 3.0F;

    public static final double LIFT_PUSH = 0.62D;

    public static final double RADIAL_PUSH = 0.42D;

    private static final double COLUMN_HEIGHT = 3.5D;

    private static final int PARTICLE_STEP = 4;

    private static final int BOSS_SCAN_INTERVAL = 20;

    private static final ResourceLocation RUMBLE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "prelude_rumble");

    private static State state = new State();

    private static final class State {
        private int clock = 1;
        private UUID bossId;
        private WindlessEntity boss;
        private long lastScan = -BOSS_SCAN_INTERVAL;
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }

        if (level.dimension() != Level.OVERWORLD) {
            return;
        }
        WindlessArena.Spec spec;
        try {
            spec = WindlessArena.spec(level);
        } catch (RuntimeException ignored) {
            return;
        }
        WindlessEntity boss = boss(level, spec);
        if (boss == null) {
            return;
        }

        if (!anyoneInside(level, spec)) {
            return;
        }
        int ground = WindlessArena.groundY(level);
        List<WindlessArena.Gust> gusts = spec.gusts();
        int spacing = spacing(gusts.size());
        int cycle = Math.floorMod(state.clock, CYCLE_TICKS);
        for (int index = 0; index < gusts.size(); index++) {
            WindlessArena.Gust gust = gusts.get(index);
            double reach = Math.max(1.0D, gust.radius());
            Vec3 at = new Vec3(spec.siteX() + gust.x(), ground, spec.siteZ() + gust.z());
            int remaining = Math.floorMod(
                    Math.floorMod((index + 1) * spacing, CYCLE_TICKS) - cycle, CYCLE_TICKS);
            if (remaining == 0) {
                erupt(level, boss, at, reach, ground, index);
            } else if (remaining <= WARN_TICKS) {
                warn(level, at, reach, remaining, index);
            }
        }
        state.clock++;
    }

    private static int spacing(int count) {
        if (count <= 1) {
            return CYCLE_TICKS;
        }
        return Math.max(MIN_SPACING_TICKS, CYCLE_TICKS / count);
    }

    private static WindlessEntity boss(ServerLevel level, WindlessArena.Spec spec) {
        long now = level.getGameTime();
        if (now - state.lastScan >= BOSS_SCAN_INTERVAL) {
            state.lastScan = now;
            state.boss = findBoss(level, spec);
        }
        WindlessEntity boss = state.boss;
        if (boss == null || !boss.isAlive() || boss.isRemoved()) {

            state.boss = null;
            state.bossId = null;
            state.clock = 1;
            return null;
        }
        if (!boss.getUUID().equals(state.bossId)) {
            state.bossId = boss.getUUID();
            state.clock = 1;
        }
        return boss;
    }

    private static WindlessEntity findBoss(ServerLevel level, WindlessArena.Spec spec) {
        int radius = spec.radius() > 0 ? spec.radius() : WindlessArena.ARENA_RADIUS;
        AABB sweep = new AABB(
                spec.siteX() - radius, level.getMinBuildHeight(), spec.siteZ() - radius,
                spec.siteX() + radius, level.getMaxBuildHeight(), spec.siteZ() + radius);
        List<WindlessEntity> found = level.getEntitiesOfClass(WindlessEntity.class, sweep);
        return found.isEmpty() ? null : found.get(0);
    }

    private static boolean anyoneInside(ServerLevel level, WindlessArena.Spec spec) {
        double radius = (spec.radius() > 0 ? spec.radius() : WindlessArena.ARENA_RADIUS) + 4.0D;
        double limit = radius * radius;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            double dx = player.getX() - spec.siteX();
            double dz = player.getZ() - spec.siteZ();
            if (dx * dx + dz * dz <= limit) {
                return true;
            }
        }
        return false;
    }

    private static void warn(ServerLevel level, Vec3 at, double reach, int remaining, int index) {
        if (remaining == WARN_TICKS) {
            SoundEvent rumble = modSound();
            if (rumble != null) {
                level.playSound(null, at.x, at.y + 0.5D, at.z, rumble,
                        SoundSource.AMBIENT, 0.9F, 0.55F + index * 0.05F);
            }
            level.playSound(null, at.x, at.y + 1.0D, at.z, SoundEvents.BREEZE_INHALE,
                    SoundSource.HOSTILE, 0.7F, 1.1F);
            notifyPlayers(level, at, reach, "ymondf.windless.gust.warn");
        }
        if (remaining % PARTICLE_STEP != 0) {
            return;
        }

        double progress = (double) (WARN_TICKS - remaining) / WARN_TICKS;
        double ring = reach * (0.35D + 0.55D * progress);
        level.sendParticles(ParticleTypes.SMALL_GUST, at.x, at.y + 0.2D + 1.2D * progress, at.z,
                1, ring * 0.4D, 0.1D, ring * 0.4D, 0.0D);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.15D + 1.6D * progress, at.z,
                4 + (int) (progress * 4.0D), ring * 0.5D, 0.15D, ring * 0.5D, 0.01D);
    }

    private static void erupt(ServerLevel level, WindlessEntity boss, Vec3 at, double reach,
                             int ground, int index) {
        level.sendParticles(ParticleTypes.GUST_EMITTER_LARGE, at.x, at.y + 0.4D, at.z,
                2, reach * 0.3D, 0.2D, reach * 0.3D, 0.0D);
        level.sendParticles(ParticleTypes.GUST, at.x, at.y + 0.6D, at.z,
                12, reach * 0.4D, 0.3D, reach * 0.4D, 0.05D);
        level.sendParticles(ParticleTypes.CLOUD, at.x, at.y + 0.3D, at.z,
                30, reach * 0.6D, 0.4D, reach * 0.6D, 0.18D);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, at.x, at.y + 1.0D, at.z,
                3, reach * 0.5D, 0.2D, reach * 0.5D, 0.0D);
        level.playSound(null, at.x, at.y, at.z, SoundEvents.WIND_CHARGE_BURST.value(),
                SoundSource.HOSTILE, 1.5F, 0.85F + index * 0.05F);
        notifyPlayers(level, at, reach, "ymondf.windless.gust.erupt");
        double limit = reach * reach;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || !inColumn(player, at, limit, ground)) {
                continue;
            }
            double dx = player.getX() - at.x;
            double dz = player.getZ() - at.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            if (distance < 1.0E-3D) {

                double angle = level.random.nextDouble() * Math.PI * 2.0D;
                dx = Math.cos(angle);
                dz = Math.sin(angle);
                distance = 1.0D;
            }
            double falloff = Mth.clamp(1.0D - distance / reach * 0.5D, 0.5D, 1.0D);
            player.push(dx / distance * RADIAL_PUSH * falloff,
                    LIFT_PUSH * falloff,
                    dz / distance * RADIAL_PUSH * falloff);
            player.hurtMarked = true;
            TrueDamage.hit(level, player, boss, DAMAGE);
        }
    }

    private static void notifyPlayers(ServerLevel level, Vec3 at, double reach, String key) {
        double limit = reach * reach;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) {
                continue;
            }
            double dx = player.getX() - at.x;
            double dz = player.getZ() - at.z;
            if (dx * dx + dz * dz <= limit) {
                player.displayClientMessage(Component.translatable(key), true);
            }
        }
    }

    private static boolean inColumn(ServerPlayer player, Vec3 at, double limit, int ground) {
        double dx = player.getX() - at.x;
        double dz = player.getZ() - at.z;
        if (dx * dx + dz * dz > limit) {
            return false;
        }
        double feet = player.getY() - ground;
        return feet > -1.0D && feet < COLUMN_HEIGHT;
    }

    private static SoundEvent modSound() {
        try {
            return BuiltInRegistries.SOUND_EVENT.get(RUMBLE);
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        state = new State();
    }

    private GustEruption() {
    }
}
