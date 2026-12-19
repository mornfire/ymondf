package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.entity.ModWindlessEntities;
import com.mornfire.ymondf.mc.entity.WindBulletEntity;
import com.mornfire.ymondf.mc.entity.WindGustEntity;
import com.mornfire.ymondf.mc.entity.WindTornadoEntity;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class WindlessSkills {

    public static final int SKILL_COUNT = 11;
    public static final int INTERVAL_TICKS = 20 * 14;
    private static final int LYRIC_HOLD_TICKS = 60;
    private static final double BODY_HEIGHT = 1.5D;

    public static void cast(WindlessEntity boss, ServerLevel level, TickScheduler scheduler,
                            int index) {
        int skill = Math.floorMod(index, SKILL_COUNT);
        lyric(boss, skill);
        switch (skill) {
            case 0 -> tornado(boss, level);
            case 1 -> gust(boss, level);
            case 2 -> barrage(boss, level, scheduler);
            case 3 -> eyeShift(boss, level, scheduler);
            case 4 -> siphon(boss, level);
            case 5 -> reverse(boss, level);
            case 6 -> shearLines(boss, level, scheduler);
            case 7 -> vortex(boss, level, scheduler);
            case 8 -> pillarPulse(boss, level, scheduler);
            case 9 -> corridor(boss, level, scheduler);
            default -> veil(boss, level);
        }
    }

    private static void tornado(WindlessEntity boss, ServerLevel level) {
        ServerPlayer target = nearest(level, boss);
        if (target == null) {
            return;
        }
        announce(boss, "ymondf.windless.skill.tornado");
        for (int index = 0; index < 4; index++) {
            double angle = Math.PI * 2.0D * index / 4.0D;
            WindTornadoEntity tornado = ModWindlessEntities.TORNADO.get().create(level);
            if (tornado == null) {
                continue;
            }
            tornado.moveTo(target.getX() + Math.cos(angle) * 6.0D, target.getY() + 0.5D,
                    target.getZ() + Math.sin(angle) * 6.0D, 0.0F, 0.0F);
            level.addFreshEntity(tornado);
        }
    }

    private static void gust(WindlessEntity boss, ServerLevel level) {
        ServerPlayer target = nearest(level, boss);
        if (target == null) {
            return;
        }
        WindGustEntity gust = ModWindlessEntities.GUST.get().create(level);
        if (gust == null) {
            return;
        }
        gust.moveTo(target.getX() + 4.0D, target.getY() + 1.0D, target.getZ() + 4.0D,
                0.0F, 0.0F);
        level.addFreshEntity(gust);
        announce(boss, "ymondf.windless.skill.gust");
    }

    private static void barrage(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.skill.barrage.warning");
        List<ServerPlayer> darkened = boss.nearbyPlayers();
        WindlessSkillFx fx = WindlessSkillFx.Holder.get();
        for (ServerPlayer player : darkened) {
            fx.fade(player, 0.55F, 20, 0x101018);
        }
        WindElementScanner.Scan scan = WindElementScanner.scan(level, boss.position());
        if (scheduler == null) {
            return;
        }
        scheduler.after(160, () -> {
            for (ServerPlayer player : darkened) {
                if (!player.isRemoved()) {
                    fx.fade(player, 0.0F, 30, 0x101018);
                }
            }
        });
        scheduler.after(200, () -> {
            announce(boss, "ymondf.windless.skill.barrage.fire");
            double launchY = boss.arenaY() + BODY_HEIGHT;
            for (int step = 0; step < 22; step++) {
                int index = step;
                scheduler.after(index * 2 + 1, () -> {
                    double z = -30.0D + index * (60.0D / 22.0D);
                    spawnBullet(level, new Vec3(boss.getX() - 30.0D, launchY, boss.getZ() + z),
                            new Vec3(0.85D, 0.0D, 0.0D), scan.bonus(), scan.color());
                });
            }
            for (int step = 0; step < 22; step++) {
                int index = step;
                scheduler.after(66 + index * 2 + 1, () -> {
                    double x = -30.0D + index * (60.0D / 22.0D);
                    spawnBullet(level, new Vec3(boss.getX() + x, launchY, boss.getZ() - 30.0D),
                            new Vec3(0.0D, 0.0D, 0.85D), scan.bonus(), scan.color());
                });
            }
        });
    }

    private static void eyeShift(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        ServerPlayer target = nearest(level, boss);
        if (target == null) {
            return;
        }
        announce(boss, "ymondf.windless.skill.eye");
        Vec3 center = target.position();
        if (scheduler == null) {
            return;
        }
        for (int step = 0; step < 8; step++) {
            int index = step;
            scheduler.after(index * 20 + 1, () -> {
                Vec3 spot = center.add(Math.cos(index * 0.9D) * 8.0D, 0.0D,
                        Math.sin(index * 0.9D) * 8.0D);
                for (ServerPlayer player : boss.nearbyPlayers()) {
                    if (player.position().distanceTo(spot) > 6.0D) {
                        player.hurt(level.damageSources().magic(), 2.0F);
                    }
                }
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD,
                        spot.x, spot.y + 0.2D, spot.z, 30, 3.0D, 0.3D, 3.0D, 0.02D);
            });
        }
    }

    private static void siphon(WindlessEntity boss, ServerLevel level) {
        WindElementScanner.Scan scan = WindElementScanner.scan(level, boss.position());
        boss.addStoredBonus(scan.bonus());
        announce(boss, "ymondf.windless.skill.siphon");
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                boss.getX(), boss.getY() + 1.0D, boss.getZ(), 40, 3.0D, 2.0D, 3.0D, 0.08D);
    }

    private static void reverse(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.skill.reverse");
        for (ServerPlayer player : boss.nearbyPlayers()) {
            Vec3 pull = boss.position().subtract(player.position()).normalize().scale(0.12D);
            player.push(pull.x, 0.02D, pull.z);
            player.hurtMarked = true;
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 0, false, false));
        }
    }

    private static void shearLines(WindlessEntity boss, ServerLevel level,
                                   TickScheduler scheduler) {
        announce(boss, "ymondf.windless.skill.lines");
        for (int line = 0; line < 3; line++) {
            double offset = (line - 1) * 10.0D;
            for (ServerPlayer player : boss.nearbyPlayers()) {
                Vec3 at = player.position();
                for (int step = -6; step <= 6; step++) {
                    Vec3 point = at.add(0.0D, 0.0D, offset + step * 2.0D);
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            point.x, point.y + 0.1D, point.z, 2, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
        }
        if (scheduler == null) {
            return;
        }

        scheduler.after(20, () -> {
            float bonus = boss.storedBonus();
            for (ServerPlayer player : boss.nearbyPlayers()) {
                player.hurt(level.damageSources().magic(), 4.0F + bonus);
            }
            level.playSound(null, boss.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 2.0F, 0.6F);
        });
    }

    private static void vortex(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.skill.vortex");
        Vec3 center = new Vec3(boss.getX(), boss.arenaY() + BODY_HEIGHT, boss.getZ());
        for (ServerPlayer player : boss.nearbyPlayers()) {
            Vec3 pull = center.subtract(player.position()).normalize().scale(0.18D);
            player.push(pull.x, 0.0D, pull.z);
            player.hurtMarked = true;
        }
        if (scheduler == null) {
            return;
        }
        scheduler.after(40, () -> {
            float bonus = boss.storedBonus();
            for (ServerPlayer player : boss.nearbyPlayers()) {
                if (player.position().distanceTo(center) < 6.0D) {
                    Vec3 away = player.position().subtract(center).normalize().scale(1.2D);
                    player.push(away.x, 0.6D, away.z);
                    player.hurtMarked = true;
                    player.hurt(level.damageSources().magic(), 5.0F + bonus);
                }
            }
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                    center.x, center.y + 1.0D, center.z, 2, 0.0D, 0.0D, 0.0D, 0.0D);
        });
    }

    private static void pillarPulse(WindlessEntity boss, ServerLevel level,
                                    TickScheduler scheduler) {
        announce(boss, "ymondf.windless.skill.pillar");
        for (ServerPlayer player : boss.nearbyPlayers()) {
            Vec3 at = player.position();
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                    at.x, at.y + 1.0D, at.z, 16, 6.0D, 2.0D, 6.0D, 0.02D);
        }
        if (scheduler == null) {
            return;
        }
        scheduler.after(30, () -> {
            for (ServerPlayer player : boss.nearbyPlayers()) {
                player.hurt(level.damageSources().magic(), 3.0F);
                player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40, 0, false, false));
            }
        });
    }

    private static void corridor(WindlessEntity boss, ServerLevel level, TickScheduler scheduler) {
        announce(boss, "ymondf.windless.skill.corridor");
        ServerPlayer target = nearest(level, boss);
        if (target == null) {
            return;
        }
        Vec3 at = target.position();
        if (scheduler == null) {
            return;
        }
        for (int step = 0; step < 10; step++) {
            int index = step;
            scheduler.after(index * 8 + 1, () -> {
                double leftX = at.x - 8.0D + index * 1.4D;
                double rightX = at.x + 8.0D - index * 1.4D;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                        leftX, at.y + 1.0D, at.z, 6, 0.3D, 1.2D, 0.3D, 0.0D);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK,
                        rightX, at.y + 1.0D, at.z, 6, 0.3D, 1.2D, 0.3D, 0.0D);
                for (ServerPlayer player : boss.nearbyPlayers()) {
                    if (Math.abs(player.getZ() - at.z) < 1.0D
                            && (Math.abs(player.getX() - leftX) < 1.2D
                                    || Math.abs(player.getX() - rightX) < 1.2D)) {
                        player.hurt(level.damageSources().magic(), 4.0F);
                    }
                }
            });
        }
    }

    private static void veil(WindlessEntity boss, ServerLevel level) {
        announce(boss, "ymondf.windless.skill.veil");
        for (ServerPlayer player : boss.nearbyPlayers()) {
            player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0, false, false));
        }
        double centerY = boss.arenaY() + BODY_HEIGHT;
        for (int index = 0; index < 24; index++) {
            double angle = Math.PI * 2.0D * index / 24.0D;
            spawnBullet(level,
                    new Vec3(boss.getX() + Math.cos(angle) * 3.0D, centerY,
                            boss.getZ() + Math.sin(angle) * 3.0D),
                    new Vec3(Math.cos(angle) * 0.5D, 0.0D, Math.sin(angle) * 0.5D),
                    boss.storedBonus(), 0xB0B0C0);
        }
    }

    private static void spawnBullet(ServerLevel level, Vec3 at, Vec3 velocity, float bonus,
                                    int color) {
        WindBulletEntity bullet = ModWindlessEntities.BULLET.get().create(level);
        if (bullet == null) {
            return;
        }
        bullet.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
        bullet.configure(velocity, bonus, color);
        level.addFreshEntity(bullet);
    }

    private static ServerPlayer nearest(ServerLevel level, WindlessEntity boss) {
        Player player = level.getNearestPlayer(boss, 48.0D);
        return player instanceof ServerPlayer server && !server.isSpectator() ? server : null;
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

    private WindlessSkills() {
    }
}
