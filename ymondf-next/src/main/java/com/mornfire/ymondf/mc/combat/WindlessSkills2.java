package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import com.mornfire.ymondf.mc.entity.ModWindlessEntities;
import com.mornfire.ymondf.mc.entity.WindBulletEntity;
import com.mornfire.ymondf.mc.entity.WindFieldEntity;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import com.mornfire.ymondf.mc.world.WindlessArena;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;

public final class WindlessSkills2 {
    public static final int SKILL_COUNT = 18;
    private static final int LYRIC_HOLD_TICKS = 60;

    private static final double BODY_HEIGHT = 1.5D;

    private static final double BURST_DEFAULT = 1.35D;

    private static final int CAGE_WARN_TICKS = 30;
    private static final int CAGE_HOLD_TICKS = 60;
    private static final double CAGE_RADIUS = 3.5D;

    private static final int LINE_WARN_TICKS = 40;
    private static final int LINE_FADE_TICKS = 30;
    private static final double LINE_LENGTH = 26.0D;
    private static final double LINE_HALF_WIDTH = 1.6D;

    private static final int PULL_TICKS = 40;
    private static final int PULL_HIT_TICKS = 80;
    private static final double PULL_RADIUS = 7.0D;

    private static final double BASE_RADIUS = WindlessArena.ARENA_RADIUS;

    private static final double GUST_RING = 12.0D;

    public static void cast(WindlessEntity boss, ServerLevel level, TickScheduler scheduler,
                            int index) {
        int skill = Math.floorMod(index, SKILL_COUNT);
        lyric(boss, skill);
        switch (skill) {
            case 0 -> gustBurst(boss, level);
            case 1 -> turbulence(boss, level);
            case 2 -> windWall(boss, level, scheduler);
            case 3 -> thousandBlades(boss, level, scheduler);
            case 4 -> overload(boss, scheduler);
            case 5 -> shrunkenEye(boss, scheduler);
            case 6 -> reverseSpin(boss, level);
            case 7 -> tornado(boss, level, scheduler);
            case 8 -> dust(boss, level);
            case 9 -> tearing(boss, level);
            case 10 -> collapse(boss, level, scheduler);
            case 11 -> hunters(boss, level);
            case 12 -> phantoms(boss, level);
            case 13 -> suffocate(boss, level);
            case 14 -> finalWind(boss, level, scheduler);
            case 15 -> windPrison(boss, level, scheduler);
            case 16 -> shearLine(boss, level, scheduler);
            case 17 -> cycloneDraw(boss, level, scheduler);
            default -> finalWind(boss, level, scheduler);
        }
    }

    private static void gustBurst(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.gust");
        for (Vec3 at : gustAnchors(boss, level)) {
            spawnFieldAt(boss, level, at);
        }
    }

    private static List<Vec3> gustAnchors(WindlessEntity boss, ServerLevel level) {
        try {
            List<BlockPos> points = WindlessArena.gustPoints(level);
            if (!points.isEmpty()) {
                List<Vec3> anchors = new ArrayList<>(points.size());
                for (BlockPos point : points) {
                    anchors.add(new Vec3(point.getX() + 0.5D, boss.arenaY(), point.getZ() + 0.5D));
                }
                return anchors;
            }
        } catch (RuntimeException ignored) {

        }
        List<Vec3> fallback = new ArrayList<>(6);
        double radius = GUST_RING * scale(level);
        for (int index = 0; index < 6; index++) {
            fallback.add(ring(boss, index, radius));
        }
        return fallback;
    }

    private static void turbulence(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.turbulence");
        double factor = burstFactor();
        for (ServerPlayer player : boss.nearbyPlayers()) {

            Vec3 random = new Vec3(level.random.nextDouble() - 0.5D, 0.05D * factor,
                    level.random.nextDouble() - 0.5D).scale(1.6D * factor);
            player.push(random.x, random.y, random.z);
            player.hurtMarked = true;
        }
    }

    private static void windWall(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.wall");
        if (scheduler == null) {
            return;
        }
        double floor = boss.arenaY();

        double factor = scale(level);
        double half = WindlessArena.SPREAD_RADIUS * factor;
        double stride = 5.0D * factor;
        double column = 4.0D * factor;
        for (int step = 0; step < 12; step++) {
            int index = step;
            scheduler.after(index * 6 + 1, () -> {
                double x = boss.getX() - half + index * stride;
                for (double z = -half; z <= half; z += column) {
                    level.sendParticles(ParticleTypes.CLOUD, x, floor + 2.0D,
                            boss.getZ() + z, 4, 0.4D, 1.6D, 0.4D, 0.02D);
                }
                for (ServerPlayer player : boss.nearbyPlayers()) {
                    if (Math.abs(player.getX() - x) < 2.5D) {
                        player.push(0.9D, 0.1D, 0.0D);
                        player.hurtMarked = true;
                        player.hurt(level.damageSources().magic(), 2.0F);
                    }
                }
            });
        }
    }

    private static void thousandBlades(WindlessEntity boss, ServerLevel level,
                                       TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.blades");
        if (scheduler == null) {
            return;
        }
        Vec3 origin = body(boss);
        for (int wave = 0; wave < 3; wave++) {
            int index = wave;
            scheduler.after(wave * 30 + 1, () -> {
                for (int shot = 0; shot < 18; shot++) {
                    double angle = Math.PI * 2.0D * shot / 18.0D + index * 0.17D;
                    spawnBullet(level, origin,
                            new Vec3(Math.cos(angle) * 0.7D, 0.0D, Math.sin(angle) * 0.7D),
                            0xE8F0FF);
                }
            });
        }
    }

    private static void overload(WindlessEntity boss, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.overload");
        boss.forceAllCharging(true);
        if (scheduler != null) {
            scheduler.after(160, () -> boss.forceAllCharging(false));
        }
    }

    private static void shrunkenEye(WindlessEntity boss, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.eye.shrink");
        boss.shrinkEye(0.55D);
        if (scheduler != null) {
            scheduler.after(200, () -> boss.shrinkEye(1.0D));
        }
    }

    private static void reverseSpin(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.reverse");
        Vec3 center = body(boss);
        for (ServerPlayer player : boss.nearbyPlayers()) {
            Vec3 pull = center.subtract(player.position()).normalize().scale(0.16D);
            player.push(pull.x, 0.02D, pull.z);
            player.hurtMarked = true;
        }
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, center.y, center.z,
                30, 10.0D, 1.0D, 10.0D, 0.1D);
    }

    private static void tornado(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.tornado");
        if (scheduler == null) {
            return;
        }
        Vec3 center = body(boss);

        double factor = scale(level);
        for (int step = 0; step < 40; step++) {
            int index = step;
            scheduler.after(index + 1, () -> {
                double angle = index * 0.28D;
                double radius = (4.0D + index * 0.6D) * factor;
                spawnBullet(level,
                        new Vec3(center.x + Math.cos(angle) * radius, center.y,
                                center.z + Math.sin(angle) * radius),
                        new Vec3(Math.cos(angle + 1.6D) * 0.35D, 0.0D,
                                Math.sin(angle + 1.6D) * 0.35D), 0xBFD8FF);
            });
        }
    }

    private static void dust(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.dust");
        for (ServerPlayer player : boss.nearbyPlayers()) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0, false, false));
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100, 1, false, false));
        }
        Vec3 center = body(boss);
        level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, center.x, center.y, center.z,
                120, 24.0D, 3.0D, 24.0D, 0.02D);
    }

    private static void tearing(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.tearing");
        for (ServerPlayer player : boss.nearbyPlayers()) {
            player.hurt(level.damageSources().magic(), 4.0F);
            Vec3 dir = new Vec3(level.random.nextDouble() - 0.5D, 0.0D,
                    level.random.nextDouble() - 0.5D).normalize().scale(0.25D);
            player.push(dir.x, 0.05D, dir.z);
            player.hurtMarked = true;
        }
    }

    private static void collapse(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.collapse");
        if (scheduler == null) {
            return;
        }
        Vec3 center = body(boss);

        double ringRadius = 22.0D * scale(level);
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        for (int index = 0; index < 14; index++) {
            double angle = Math.PI * 2.0D * index / 14.0D;
            Vec3 at = new Vec3(center.x + Math.cos(angle) * ringRadius, center.y,
                    center.z + Math.sin(angle) * ringRadius);
            int step = index;
            scheduler.after(index * 3 + 1, () -> {
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z,
                        1, 0.0D, 0.0D, 0.0D, 0.0D);
                for (ServerPlayer player : boss.nearbyPlayers()) {
                    if (player.position().distanceTo(at) < 4.0D) {
                        player.hurt(level.damageSources().magic(), 5.0F);
                        fx.shake(player, 0.6F, 6);
                    }
                }
                if (step == 0) {
                    for (ServerPlayer player : boss.nearbyPlayers()) {
                        fx.shape(player, 3, at, at, 0xB0C8FF, 4.0F, 20, 0.0F);
                    }
                }
            });
        }
    }

    private static void hunters(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.hunters");
        for (ServerPlayer player : boss.nearbyPlayers()) {
            for (int index = 0; index < 6; index++) {
                double angle = Math.PI * 2.0D * index / 6.0D;
                Vec3 from = player.position().add(Math.cos(angle) * 6.0D, 1.0D,
                        Math.sin(angle) * 6.0D);
                spawnBullet(level, from,
                        new Vec3(-Math.cos(angle) * 0.35D, 0.0D, -Math.sin(angle) * 0.35D),
                        0xFFD8A0);
            }
        }
    }

    private static void phantoms(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.phantoms");
        Vec3 center = body(boss);
        double ringRadius = 14.0D * scale(level);
        for (int index = 0; index < 4; index++) {
            double angle = Math.PI * 2.0D * index / 4.0D;
            Vec3 at = new Vec3(center.x + Math.cos(angle) * ringRadius, center.y,
                    center.z + Math.sin(angle) * ringRadius);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y, at.z,
                    20, 1.0D, 2.0D, 1.0D, 0.02D);
            for (int shot = 0; shot < 8; shot++) {
                double spread = angle + (shot - 4) * 0.2D;
                spawnBullet(level, at,
                        new Vec3(Math.cos(spread) * 0.45D, 0.0D, Math.sin(spread) * 0.45D),
                        0xC8B0FF);
            }
        }
    }

    private static void suffocate(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.p2.suffocate");
        Vec3 center = body(boss);

        double reach = 20.0D * scale(level);
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        for (ServerPlayer player : boss.nearbyPlayers()) {
            if (player.position().distanceTo(center) < reach) {
                player.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 120, 2, false, false));
                player.hurt(level.damageSources().magic(), 3.0F);
            }
            fx.shape(player, 4, center, center, 0xC8D8FF, 20.0F, 30, 0.0F);
        }
        level.sendParticles(ParticleTypes.CLOUD, center.x, center.y + 2.0D, center.z,
                160, reach, 2.0D, reach, 0.05D);
    }

    private static void finalWind(WindlessEntity boss, ServerLevel level,
                                  TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.final");
        boss.forceAllCharging(true);
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        for (ServerPlayer player : boss.nearbyPlayers()) {
            fx.shake(player, 1.0F, 20);
            fx.shape(player, 5, body(boss), body(boss), 0xE0F0FF, 30.0F, 60, 0.0F);
        }
        if (scheduler == null) {
            return;
        }

        double fieldRing = 18.0D * scale(level);
        for (int step = 0; step < 12; step++) {
            int index = step;
            scheduler.after(index * 20 + 1, () -> {
                spawnFieldAt(boss, level, ring(boss, index, fieldRing));
                if (index == 6) {
                    boss.shrinkEye(0.6D);
                }
            });
        }
        scheduler.after(240, () -> {
            boss.forceAllCharging(false);
            boss.shrinkEye(1.0D);
        });
    }

    private static Vec3 body(WindlessEntity boss) {
        return new Vec3(boss.getX(), boss.arenaY() + BODY_HEIGHT, boss.getZ());
    }

    private static void windPrison(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.prison");
        List<Vec3> cages = new ArrayList<>();
        for (ServerPlayer player : boss.nearbyPlayers()) {
            cages.add(player.position());
        }
        if (cages.isEmpty()) {
            return;
        }
        double floor = boss.arenaY();

        List<ServerPlayer> struck = new ArrayList<>();
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        cue(level, body(boss), "prelude_breath", 3.0F, 0.55F);
        for (Vec3 cage : cages) {
            cageRing(level, cage, floor);
            Vec3 ring = new Vec3(cage.x, floor + 0.1D, cage.z);
            for (ServerPlayer player : boss.nearbyPlayers()) {
                fx.shape(player, 0, ring, ring, 0xB8D4FF, (float) CAGE_RADIUS,
                        CAGE_WARN_TICKS, 0.0F);
            }
        }
        if (scheduler == null) {
            return;
        }

        scheduler.after(10, () -> redrawCages(level, cages, floor + 0.1D));
        scheduler.after(20, () -> redrawCages(level, cages, floor + 0.1D));
        scheduler.after(CAGE_WARN_TICKS, () -> {
            cue(level, body(boss), "prelude_rumble", 3.2F, 0.9F);
            for (Vec3 cage : cages) {
                for (int point = 0; point < 32; point++) {
                    double angle = Math.PI * 2.0D * point / 32.0D;
                    level.sendParticles(ParticleTypes.CLOUD,
                            cage.x + Math.cos(angle) * CAGE_RADIUS, floor + 1.0D,
                            cage.z + Math.sin(angle) * CAGE_RADIUS, 2, 0.15D, 1.2D, 0.15D, 0.01D);
                }
                for (ServerPlayer player : boss.nearbyPlayers()) {
                    if (!insideCage(player, cage) || struck.contains(player)) {
                        continue;
                    }
                    struck.add(player);
                    player.hurt(level.damageSources().magic(), 2.0F);
                    player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                            CAGE_HOLD_TICKS, 1, false, false));
                }
            }
        });

        for (int step = 0; step < CAGE_HOLD_TICKS / 2; step++) {
            scheduler.after(CAGE_WARN_TICKS + 1L + step * 2L, () -> keepLow(boss, cages));
        }

        for (int step = 0; step < CAGE_HOLD_TICKS / 10; step++) {
            int index = step;
            scheduler.after(CAGE_WARN_TICKS + 1L + step * 10L, () ->
                    redrawCages(level, cages, floor + 0.2D + index * 0.12D));
        }
        scheduler.after(CAGE_WARN_TICKS + CAGE_HOLD_TICKS, () -> {
            cue(level, body(boss), "prelude_breath", 2.2F, 1.25F);
            for (Vec3 cage : cages) {
                level.sendParticles(ParticleTypes.CLOUD, cage.x, floor + 1.0D, cage.z,
                        20, CAGE_RADIUS * 0.7D, 1.4D, CAGE_RADIUS * 0.7D, 0.04D);
            }
        });
    }

    private static void redrawCages(ServerLevel level, List<Vec3> cages, double y) {
        for (Vec3 cage : cages) {
            for (int point = 0; point < 20; point++) {
                double angle = Math.PI * 2.0D * point / 20.0D;
                level.sendParticles(ParticleTypes.END_ROD,
                        cage.x + Math.cos(angle) * CAGE_RADIUS, y,
                        cage.z + Math.sin(angle) * CAGE_RADIUS, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
        }
    }

    private static void cageRing(ServerLevel level, Vec3 cage, double floor) {
        for (int point = 0; point < 24; point++) {
            double angle = Math.PI * 2.0D * point / 24.0D;
            level.sendParticles(ParticleTypes.END_ROD,
                    cage.x + Math.cos(angle) * CAGE_RADIUS, floor + 0.1D,
                    cage.z + Math.sin(angle) * CAGE_RADIUS, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
        for (int point = 0; point < 12; point++) {
            double angle = Math.PI * 2.0D * point / 12.0D;
            level.sendParticles(ParticleTypes.CLOUD,
                    cage.x + Math.cos(angle) * CAGE_RADIUS, floor + 1.0D,
                    cage.z + Math.sin(angle) * CAGE_RADIUS, 4, 0.1D, 1.0D, 0.1D, 0.01D);
        }
    }

    private static boolean insideCage(ServerPlayer player, Vec3 cage) {
        return Math.hypot(player.getX() - cage.x, player.getZ() - cage.z) <= CAGE_RADIUS + 0.2D;
    }

    private static void keepLow(WindlessEntity boss, List<Vec3> cages) {
        for (ServerPlayer player : boss.nearbyPlayers()) {
            boolean caged = false;
            for (Vec3 cage : cages) {
                if (insideCage(player, cage)) {
                    caged = true;
                    break;
                }
            }
            if (!caged) {
                continue;
            }
            Vec3 motion = player.getDeltaMovement();
            if (motion.y > 0.05D) {
                player.setDeltaMovement(motion.x, 0.05D, motion.z);
                player.hurtMarked = true;
            }
        }
    }

    private static void shearLine(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.shear");
        Vec3 origin = body(boss);
        Vec3 aim = aimAtNearest(boss);
        double floor = boss.arenaY();
        double length = LINE_LENGTH * scale(level);
        Vec3 end = new Vec3(origin.x + aim.x * length, origin.y, origin.z + aim.z * length);
        cue(level, origin, "prelude_whisper", 3.0F, 0.7F);
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        for (ServerPlayer player : boss.nearbyPlayers()) {
            fx.shape(player, 1, origin, end, 0xE4F2FF, 0.6F, LINE_WARN_TICKS, 0.0F);
        }
        lineDust(level, origin, end, floor);
        if (scheduler == null) {
            return;
        }

        for (int step = 1; step <= 7; step++) {
            scheduler.after(step * 5L, () -> lineDust(level, origin, end, floor));
        }
        scheduler.after(LINE_WARN_TICKS, () -> {
            cue(level, origin, "prelude_rumble", 3.4F, 1.25F);
            Vec3 mid = new Vec3((origin.x + end.x) * 0.5D, origin.y,
                    (origin.z + end.z) * 0.5D);
            for (ServerPlayer player : boss.nearbyPlayers()) {
                if (lineDistance(player.position(), origin, end) <= LINE_HALF_WIDTH) {
                    player.hurt(level.damageSources().magic(), 5.0F);
                    player.push(aim.x * 0.45D, 0.12D, aim.z * 0.45D);
                    player.hurtMarked = true;
                }
                fx.shape(player, 2, mid, mid, 0xFFFFFF, 5.0F, 12,
                        (float) Math.toDegrees(Math.atan2(aim.x, aim.z)));
                fx.shake(player, 0.4F, 6);
            }
            lineDust(level, origin, end, floor);
            for (int point = 0; point < 14; point++) {
                double t = point / 13.0D;
                level.sendParticles(ParticleTypes.SWEEP_ATTACK,
                        origin.x + (end.x - origin.x) * t, floor + 0.8D,
                        origin.z + (end.z - origin.z) * t, 2, 0.2D, 0.8D, 0.2D, 0.0D);
            }
        });
        scheduler.after(LINE_WARN_TICKS + LINE_FADE_TICKS, () -> {
            lineDust(level, origin, end, floor);
            for (ServerPlayer player : boss.nearbyPlayers()) {
                fx.shape(player, 1, origin, end, 0x8FB8E0, 0.3F, 8, 0.0F);
            }
        });
    }

    private static Vec3 aimAtNearest(WindlessEntity boss) {
        Vec3 origin = body(boss);
        ServerPlayer nearest = null;
        double best = Double.MAX_VALUE;
        for (ServerPlayer player : boss.nearbyPlayers()) {
            double distance = player.position().distanceToSqr(origin);
            if (distance < best) {
                best = distance;
                nearest = player;
            }
        }
        Vec3 flat = nearest == null ? boss.getLookAngle() : nearest.position().subtract(origin);
        flat = new Vec3(flat.x, 0.0D, flat.z);
        return flat.lengthSqr() < 1.0E-4D ? new Vec3(1.0D, 0.0D, 0.0D) : flat.normalize();
    }

    private static void lineDust(ServerLevel level, Vec3 from, Vec3 to, double floor) {
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        int points = Math.max(2, (int) Math.ceil(Math.hypot(dx, dz) / 1.5D));
        for (int point = 0; point <= points; point++) {
            double t = point / (double) points;
            level.sendParticles(ParticleTypes.END_ROD, from.x + dx * t, floor + 0.15D,
                    from.z + dz * t, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static double lineDistance(Vec3 point, Vec3 from, Vec3 to) {
        double ax = to.x - from.x;
        double az = to.z - from.z;
        double lengthSqr = ax * ax + az * az;
        if (lengthSqr < 1.0E-4D) {
            return Math.hypot(point.x - from.x, point.z - from.z);
        }
        double t = ((point.x - from.x) * ax + (point.z - from.z) * az) / lengthSqr;
        t = Math.max(0.0D, Math.min(1.0D, t));
        return Math.hypot(point.x - (from.x + ax * t), point.z - (from.z + az * t));
    }

    private static void cycloneDraw(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.p2.cyclone");
        Vec3 center = body(boss);
        double floor = boss.arenaY();
        double radius = PULL_RADIUS * scale(level);
        cue(level, center, "prelude_breath", 3.2F, 0.5F);
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        for (ServerPlayer player : boss.nearbyPlayers()) {
            fx.shape(player, 5, center, center, 0xC8D8FF, (float) radius, PULL_TICKS, 0.0F);
            fx.shake(player, 0.2F, 8);
        }
        if (scheduler == null) {
            return;
        }
        for (int step = 0; step < PULL_TICKS / 2; step++) {
            scheduler.after(step * 2L + 1L, () -> {
                for (ServerPlayer player : boss.nearbyPlayers()) {
                    Vec3 toward = new Vec3(center.x - player.getX(), 0.0D,
                            center.z - player.getZ());
                    if (toward.lengthSqr() < 0.25D) {
                        continue;
                    }
                    Vec3 pull = toward.normalize().scale(0.12D);
                    player.push(pull.x, 0.02D, pull.z);
                    player.hurtMarked = true;
                }
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, center.x, floor + 1.0D,
                        center.z, 10, radius * 0.45D, 0.6D, radius * 0.45D, 0.02D);
            });
        }

        int warnStart = PULL_TICKS + 4;
        scheduler.after(warnStart, () -> {
            cue(level, center, "prelude_whisper", 3.0F, 0.9F);
            ringDust(level, center, floor, radius, 36);
            for (ServerPlayer player : boss.nearbyPlayers()) {
                fx.shape(player, 0, center, center, 0xD8E4FF, (float) radius,
                        PULL_HIT_TICKS - warnStart, 0.0F);
            }
        });
        scheduler.after(PULL_HIT_TICKS - 20L, () -> ringDust(level, center, floor, radius, 28));
        scheduler.after(PULL_HIT_TICKS, () -> {
            announce(boss, "ymondf.windless.burst");
            cue(level, center, "prelude_rumble", 3.6F, 0.8F);
            for (ServerPlayer player : boss.nearbyPlayers()) {
                if (Math.hypot(player.getX() - center.x, player.getZ() - center.z) > radius) {
                    continue;
                }
                Vec3 away = new Vec3(player.getX() - center.x, 0.0D, player.getZ() - center.z);
                if (away.lengthSqr() < 1.0E-4D) {
                    away = new Vec3(1.0D, 0.0D, 0.0D);
                }
                away = away.normalize().scale(1.1D);
                player.push(away.x, 0.55D, away.z);
                player.hurtMarked = true;
                player.hurt(level.damageSources().magic(), 5.0F);
                fx.shake(player, 0.8F, 10);
            }
            level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, center.x, center.y, center.z,
                    2, 0.0D, 0.0D, 0.0D, 0.0D);
            level.sendParticles(ParticleTypes.CLOUD, center.x, floor + 1.0D, center.z,
                    80, radius, 1.5D, radius, 0.08D);
            for (ServerPlayer player : boss.nearbyPlayers()) {
                fx.shape(player, 4, center, center, 0xE8F0FF, (float) radius, 14, 0.0F);
            }
        });
    }

    private static void ringDust(ServerLevel level, Vec3 center, double floor, double radius,
                                 int points) {
        for (int point = 0; point < points; point++) {
            double angle = Math.PI * 2.0D * point / points;
            level.sendParticles(ParticleTypes.END_ROD,
                    center.x + Math.cos(angle) * radius, floor + 0.15D,
                    center.z + Math.sin(angle) * radius, 1, 0.0D, 0.0D, 0.0D, 0.0D);
        }
    }

    private static void cue(ServerLevel level, Vec3 at, String id, float volume, float pitch) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT
                .getOptional(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, id))
                .orElse(null);
        if (sound == null) {
            return;
        }
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    private static Vec3 ring(WindlessEntity boss, int index, double radius) {
        double angle = Math.PI * 2.0D * index / 6.0D;
        return new Vec3(boss.getX() + Math.cos(angle) * radius, boss.arenaY() + BODY_HEIGHT,
                boss.getZ() + Math.sin(angle) * radius);
    }

    private static double scale(ServerLevel level) {
        try {
            int radius = WindlessArena.spec(level).radius();
            if (radius > 0) {
                return (double) radius / BASE_RADIUS;
            }
        } catch (RuntimeException ignored) {

        }
        return 1.0D;
    }

    private static void spawnFieldAt(WindlessEntity boss, ServerLevel level, Vec3 at) {
        WindFieldEntity field = ModWindlessEntities.FIELD.get().create(level);
        if (field == null) {
            return;
        }

        field.moveTo(at.x, boss.arenaY(), at.z, 0.0F, 0.0F);
        level.addFreshEntity(field);
    }

    private static void spawnBullet(ServerLevel level, Vec3 at, Vec3 velocity, int color) {
        WindBulletEntity bullet = ModWindlessEntities.BULLET.get().create(level);
        if (bullet == null) {
            return;
        }
        bullet.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        bullet.configure(velocity, 2.0F, color);
        level.addFreshEntity(bullet);
    }

    private static void lyric(WindlessEntity boss, int index) {
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        int line = Math.floorMod(index, 8) + 1;
        for (ServerPlayer player : boss.nearbyPlayers()) {
            fx.lyric(player, line, LYRIC_HOLD_TICKS);
        }
    }

    private static void announce(WindlessEntity boss, String key) {
        for (ServerPlayer player : boss.nearbyPlayers()) {
            player.displayClientMessage(Component.translatable(key), true);
        }
    }

    private static double burstFactor() {
        try {
            return YmondfConfig.WINDLESS_BURST.get() / BURST_DEFAULT;
        } catch (RuntimeException ignored) {
            return 1.0D;
        }
    }

    private WindlessSkills2() {
    }
}
