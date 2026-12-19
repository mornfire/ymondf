package com.mornfire.ymondf.mc.combat;

import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import com.mornfire.ymondf.mc.entity.AvatarFxEntity;
import com.mornfire.ymondf.mc.entity.MoonAllyEntity;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import com.mornfire.ymondf.mc.net.ShakePayload;
import com.mornfire.ymondf.mc.net.SkillFxPayload;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import com.mornfire.ymondf.mc.world.ArenaGuardEvents;
import com.mornfire.ymondf.mc.world.ArenaMutationData;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

public final class AvatarSkills {

    private static final int[] PALETTE = {0x6A5CFF, 0x9A7BFF, 0xFFF3C4, 0xFF3B5C};

    private static final int C0 = 0x6A5CFF;
    private static final int C1 = 0x9A7BFF;
    private static final int C2 = 0xFFF3C4;
    private static final int C3 = 0xFF3B5C;

    private static final int FX_ORB = 0;
    private static final int FX_SLASH = 2;
    private static final int FX_BEAM = 3;
    private static final int FX_METEOR = 5;
    private static final int FX_SHOCK = 8;

    private static final int[] FIRST_CAST_DELAY = {50, 44, 38, 32};

    private static final AABB ARENA_SWEEP = new AABB(-140.0D, 60.0D, -48.0D, 48.0D, 200.0D, 48.0D);

    public static final class State {
        private int phase = -1;
        private int cooldown;
        private int busyTicks;
        private int lastIndex = -1;

        public void restart(int phase) {
            this.phase = phase;
            this.cooldown = FIRST_CAST_DELAY[Mth.clamp(phase, 0, FIRST_CAST_DELAY.length - 1)];
            this.busyTicks = 0;
            this.lastIndex = -1;
        }
    }

    public static void reset(MoonAvatarEntity boss) {
        if (boss == null) {
            return;
        }
        boss.skillState().restart(boss.getPhase());
    }

    public static int ultimateLeadTicks() {
        try {
            return YmondfConfig.ULTIMATE_LEAD.get();
        } catch (RuntimeException ignored) {
            return MoonAvatarDuel.ULTIMATE_LEAD_TICKS;
        }
    }

    public static void clearArenaMobs(ServerLevel level) {
        for (Monster mob : level.getEntitiesOfClass(Monster.class, ARENA_SWEEP)) {
            if (mob instanceof MoonAvatarEntity || mob instanceof MoonAllyEntity) {
                continue;
            }
            mob.discard();
        }
    }

    public static void tick(MoonAvatarEntity boss, ServerLevel level) {
        if (boss == null || level == null || boss.isRemoved() || boss.isDeathTriggered()
                || !boss.isAlive() || boss.isClone()) {
            return;
        }

        if (boss.isDormant()) {
            return;
        }
        State state = boss.skillState();
        int phase = boss.getPhase();
        if (state.phase != phase) {
            state.restart(phase);
        }
        if (state.busyTicks > 0) {
            state.busyTicks--;
        }
        if (state.cooldown > 0) {
            state.cooldown--;
        }
        if (state.busyTicks > 0 || state.cooldown > 0) {
            return;
        }
        int index = choose(level, state, phase);
        if (index < 0) {
            return;
        }
        fire(boss, level, index, resolveTarget(boss, level));
    }

    private static void fire(MoonAvatarEntity boss, ServerLevel level, int index,
                             LivingEntity target) {
        Skill skill = SKILLS.get(index);
        Vec3 origin = boss.position();
        float aim = target == null ? boss.getYRot() : Context.yawTo(origin, target.position());
        skill.effect().cast(new Context(boss, level, skill, origin, aim, target));

        boss.setCast(skill.window());
        State state = boss.skillState();
        state.phase = boss.getPhase();
        state.lastIndex = index;
        state.busyTicks = Math.max(state.busyTicks, skill.total());
        state.cooldown = Math.max(state.cooldown, skill.cooldown());
    }

    private static int choose(ServerLevel level, State state, int phase) {
        int[] pool = POOLS[Mth.clamp(phase, 0, POOLS.length - 1)];
        if (pool.length == 0) {
            return -1;
        }
        int pick = pool[level.random.nextInt(pool.length)];
        if (pool.length > 1 && pick == state.lastIndex) {

            int offset = 1 + level.random.nextInt(pool.length - 1);
            pick = pool[(pick - pool[0] + offset) % pool.length];
        }
        return pick;
    }

    private static LivingEntity resolveTarget(MoonAvatarEntity boss, ServerLevel level) {
        LivingEntity target = boss.getTarget();
        if (target != null && target.isAlive()) {
            return target;
        }
        Player nearest = level.getNearestPlayer(boss, 40.0D);
        return nearest != null && nearest.isAlive() ? nearest : null;
    }

    public static void applyUltimateImpact(MoonAvatarEntity boss, ServerLevel level, int phase) {

        ArenaMutationData.restoreAll(level);
        switch (phase) {
            case 0 -> {
                shake(level, 0.8F, 20);

                for (Player player : playersNear(level, boss.position(), 40.0D)) {
                    player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 160, 1, false, true));
                }
                Vec3 at = boss.position();
                for (int ring = 1; ring <= 4; ring++) {
                    int radius = ring * 5;
                    int delay = ring * 4;
                    schedule(level, delay, () -> {
                        fx(level, FX_SHOCK, at, at, C0, radius, 24, 0);
                        damageNear(level, boss, at, radius, 8.0F);
                    });
                }
                damageNear(level, boss, at, 14.0D, 20.0F);
            }
            case 1 -> {
                shake(level, 0.6F, 20);

                for (int sword = 0; sword < 10; sword++) {
                    int delay = sword * 4;
                    schedule(level, delay, () -> {
                        Player target = nearestPlayer(level, boss.position(), 30.0D);
                        Vec3 at = target == null
                                ? boss.position()
                                : target.position().add(
                                        (level.random.nextDouble() - 0.5D) * 6.0D, 0.0D,
                                        (level.random.nextDouble() - 0.5D) * 6.0D);
                        fx(level, FX_METEOR, at, at.add(0, 18, 0), C1, 1.6F, 22, 0);
                        schedule(level, 8, () -> {
                            fx(level, FX_SLASH, at, at, C1, 2.6F, 14,
                                    level.random.nextFloat() * 360.0F);
                            damageNear(level, boss, at, 2.4D, 10.0F);
                        });
                    });
                }
            }
            case 2 -> {
                shake(level, 1.0F, 30);

                for (Player player : playersNear(level, boss.position(), 40.0D)) {
                    player.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 200, 2, false, true));
                }
                Vec3 from = boss.position().add(0.0D, 1.2D, 0.0D);
                for (int step = 0; step < 12; step++) {
                    int delay = step * 5;
                    float angle = step * 14.0F;
                    schedule(level, delay, () -> {
                        for (int beam = 0; beam < 3; beam++) {
                            float yaw = angle + beam * 120.0F;
                            Vec3 dir = new Vec3(-Math.sin(Math.toRadians(yaw)), 0.0D,
                                    Math.cos(Math.toRadians(yaw)));
                            Vec3 to = from.add(dir.scale(26.0D));
                            fx(level, FX_BEAM, from, to, C2, 1.1F, 12, 0);
                            for (Player player : playersNear(level, from, 26.0D)) {
                                if (distanceToRay(player.position().add(0, 1, 0), from, dir) <= 1.6D) {
                                    player.hurt(level.damageSources().indirectMagic(boss, boss), 8.0F);
                                }
                            }
                        }
                    });
                }
            }
            default -> {
                shake(level, 1.2F, 30);

                Vec3 center = ArenaBuilder.CENTER;

                ArenaGuardEvents.withMechanicWrite(level, () -> collapseEdges(level));
                fx(level, FX_SHOCK, center, center, C3, 30.0F, 40, 0);
                schedule(level, 40, () -> {
                    shake(level, 2.2F, 40);
                    fx(level, FX_SHOCK, center, center, C3, 40.0F, 40, 0);
                    fx(level, FX_ORB, center.add(0, 3, 0), center, C3, 12.0F, 30, 0);
                    for (Player player : playersNear(level, center, 40.0D)) {
                        double distance = Math.sqrt(
                                Math.pow(player.getX() - 0.5D, 2)
                                        + Math.pow(player.getZ() - 0.5D, 2));

                        if (distance > 5.0D) {
                            player.hurt(level.damageSources().indirectMagic(boss, boss), 12.0F);
                        }
                    }
                });
                schedule(level, 140, () -> ArenaMutationData.restoreAll(level));
            }
        }
    }

    private static void collapseEdges(ServerLevel level) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = -30; x <= 30; x++) {
            for (int z = -30; z <= 30; z++) {
                double distance = Math.sqrt(x * x + z * z);
                if (distance < 10.0D || distance > 30.0D) {
                    continue;
                }
                cursor.set((int) ArenaBuilder.CENTER.x + x, ArenaBuilder.SURFACE_Y,
                        (int) ArenaBuilder.CENTER.z + z);
                if (level.getBlockState(cursor).isAir()) {
                    continue;
                }
                ArenaMutationData.remember(level, cursor.immutable(),
                        level.getBlockState(cursor));
                level.setBlock(cursor, Blocks.AIR.defaultBlockState(), 2);
            }
        }
    }

    private static List<Player> playersNear(ServerLevel level, Vec3 at, double radius) {
        double radiusSqr = radius * radius;
        List<Player> list = new ArrayList<>();
        for (Player player : level.players()) {
            if (!player.isSpectator() && player.isAlive()
                    && player.distanceToSqr(at) <= radiusSqr) {
                list.add(player);
            }
        }
        return list;
    }

    private static Player nearestPlayer(ServerLevel level, Vec3 at, double radius) {
        Player best = null;
        double bestSqr = radius * radius;
        for (Player player : level.players()) {
            if (player.isSpectator() || !player.isAlive()) {
                continue;
            }
            double distance = player.distanceToSqr(at);
            if (distance <= bestSqr) {
                bestSqr = distance;
                best = player;
            }
        }
        return best;
    }

    private static void damageNear(ServerLevel level, LivingEntity source, Vec3 at,
                                  double radius, float amount) {
        for (Player player : playersNear(level, at, radius)) {
            player.hurt(level.damageSources().indirectMagic(source, source), amount);
        }
    }

    private static double distanceToRay(Vec3 point, Vec3 origin, Vec3 dir) {
        Vec3 offset = point.subtract(origin);
        Vec3 unit = dir.normalize();
        double dot = offset.dot(unit);
        if (dot < 0.0D) {
            return offset.length();
        }
        return offset.subtract(unit.scale(dot)).length();
    }

    private static void fx(ServerLevel level, int kind, Vec3 at, Vec3 to, int color, float size,
                           int life, float param) {
        SkillFxPayload payload = new SkillFxPayload(kind, at, to, color, size, life, param);
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private static void shake(ServerLevel level, float intensity, int ticks) {
        ShakePayload payload = new ShakePayload(intensity, ticks);
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }

    private static void schedule(ServerLevel level, int delay, Runnable action) {
        if (delay <= 0) {
            action.run();
            return;
        }
        TickScheduler scheduler = YmondfMod.services().get(TickScheduler.class);
        scheduler.after(delay, action);
    }

    public record Skill(String name, int phase, int telegraph, int window, int recovery,
                        int cooldown, Effect effect) {
        public int color() {
            return PALETTE[Mth.clamp(phase, 0, PALETTE.length - 1)];
        }

        public int total() {
            return window + recovery;
        }

        @FunctionalInterface
        public interface Effect {
            void cast(Context context);
        }
    }

    public record Context(MoonAvatarEntity boss, ServerLevel level, Skill skill, Vec3 origin,
                          float aim, LivingEntity target) {

        public int color() {
            return skill.color();
        }

        public int telegraph() {
            return skill.telegraph();
        }

        public int window() {
            return skill.window();
        }

        public Vec3 eye() {
            return origin.add(0.0D, 1.4D, 0.0D);
        }

        public Vec3 targetFeet() {
            return target == null ? origin.add(forward(aim).scale(6.0D)) : target.position();
        }

        public Vec3 lead(double ticks) {
            if (target == null) {
                return targetFeet();
            }
            Vec3 drift = target.getDeltaMovement().multiply(1.0D, 0.0D, 1.0D).scale(ticks);
            if (drift.lengthSqr() > 16.0D) {
                drift = drift.normalize().scale(4.0D);
            }
            return target.position().add(drift);
        }

        public double nextDouble() {
            return level.random.nextDouble();
        }

        public static Vec3 forward(float yaw) {
            float radians = yaw * Mth.DEG_TO_RAD;
            return new Vec3(-Mth.sin(radians), 0.0D, Mth.cos(radians));
        }

        public static Vec3 right(float yaw) {
            float radians = yaw * Mth.DEG_TO_RAD;
            return new Vec3(Mth.cos(radians), 0.0D, Mth.sin(radians));
        }

        public static float yawTo(Vec3 from, Vec3 to) {
            double dx = to.x - from.x;
            double dz = to.z - from.z;
            if (dx * dx + dz * dz < 1.0E-6D) {
                return 0.0F;
            }
            return (float) Math.toDegrees(Math.atan2(-dx, dz));
        }

        public void sound(net.minecraft.sounds.SoundEvent event, float volume, float pitch) {
            level.playSound(null, boss.getX(), boss.getY(), boss.getZ(), event,
                    net.minecraft.sounds.SoundSource.NEUTRAL, volume, pitch);
        }

        public AvatarFxEntity warn(int kind, Vec3 pos, float radius, float length, float width,
                                   float angle, int ticks) {
            AvatarFxEntity fx = AvatarFxEntity.spawn(level, kind, pos);
            if (fx == null) {
                return null;
            }
            return fx.setRadius(radius).setLength(length).setWidth(width).setAngle(angle)
                    .setColor(color()).setDamage(0.0F).setActive(0, 0)
                    .setMaxAge(Math.max(1, ticks)).setOwnerId(boss.getId());
        }

        public void warnRing(Vec3 center, float radius, int ticks) {
            warn(AvatarFxEntity.RING, center, radius, 0.0F, 0.0F, 0.0F, ticks);
        }

        public void warnLine(int kind, Vec3 from, float length, float width, float angle,
                             int ticks) {
            warn(kind, from, 0.0F, length, width, angle, ticks);
        }

        public AvatarFxEntity hit(int kind, Vec3 pos, float radius, float length, float width,
                                  float angle, int from, int to, float damage) {
            return hit(kind, pos, radius, length, width, angle, from, to, damage, Vec3.ZERO);
        }

        public AvatarFxEntity hit(int kind, Vec3 pos, float radius, float length, float width,
                                  float angle, int from, int to, float damage, Vec3 velocity) {
            AvatarFxEntity fx = AvatarFxEntity.spawn(level, kind, pos);
            if (fx == null) {
                return null;
            }
            return fx.setRadius(radius).setLength(length).setWidth(width).setAngle(angle)
                    .setColor(color()).setDamage(damage).setActive(from, to)
                    .setMaxAge(Math.max(to + 1, skill.total()))
                    .setOwnerId(boss.getId()).setVelocity(velocity);
        }
    }

    private static final int[][] POOLS = {
            {0, 1, 2, 3, 4, 5},
            {6, 7, 8, 9, 10, 11},
            {12, 13, 14, 15, 16, 17},
            {18, 19, 20, 21, 22, 23, 24},
    };

    private static final int RING = AvatarFxEntity.RING;
    private static final int BEAM = AvatarFxEntity.BEAM;
    private static final int SWORD = AvatarFxEntity.SWORD;
    private static final int PILLAR = AvatarFxEntity.PILLAR;
    private static final int NOVA = AvatarFxEntity.NOVA;
    private static final int VORTEX = AvatarFxEntity.VORTEX;
    private static final int WALL = AvatarFxEntity.WALL;
    private static final int METEOR = AvatarFxEntity.METEOR;
    private static final int FIELD = AvatarFxEntity.FIELD;

    private static final List<Skill> SKILLS = List.of(
            new Skill("新月斩", 0, 12, 18, 14, 80, AvatarSkills::newMoonSlash),
            new Skill("碎地环", 0, 16, 22, 12, 90, AvatarSkills::shatteredRing),
            new Skill("星屑追矢", 0, 8, 24, 12, 75, AvatarSkills::starSeeker),
            new Skill("幽影柱", 0, 14, 22, 14, 95, AvatarSkills::umbralPillar),
            new Skill("引力漩涡", 0, 12, 40, 12, 100, AvatarSkills::gravityMaelstrom),
            new Skill("月鳞新星", 0, 18, 22, 12, 85, AvatarSkills::moonScaleNova),
            new Skill("双弦月弧", 1, 12, 18, 14, 85, AvatarSkills::twinCrescent),
            new Skill("回旋月刃", 1, 10, 26, 16, 90, AvatarSkills::returningBlade),
            new Skill("地裂推进", 1, 16, 38, 16, 110, AvatarSkills::earthfurrow),
            new Skill("环刃收束", 1, 14, 20, 12, 85, AvatarSkills::ringBladeSeal),
            new Skill("冰月尖刺", 1, 18, 24, 16, 100, AvatarSkills::frostSpikes),
            new Skill("满月耀斑", 1, 14, 34, 14, 95, AvatarSkills::fullMoonFlare),
            new Skill("月华奔流", 2, 14, 36, 18, 110, AvatarSkills::moonTorrent),
            new Skill("星陨连珠", 2, 12, 32, 16, 105, AvatarSkills::starfall),
            new Skill("皎月冲击波", 2, 16, 30, 20, 115, AvatarSkills::hallowedShockwave),
            new Skill("光柱牢笼", 2, 18, 32, 18, 105, AvatarSkills::lightCage),
            new Skill("时滞漩涡", 2, 16, 46, 18, 120, AvatarSkills::stasisVortex),
            new Skill("月痕地场", 2, 18, 40, 16, 115, AvatarSkills::moonScarField),
            new Skill("血月陨星", 3, 20, 23, 26, 130, AvatarSkills::bloodMoonMeteor),
            new Skill("双月断空", 3, 14, 21, 20, 120, AvatarSkills::twinMoonCleave),
            new Skill("血潮漩涡", 3, 18, 50, 20, 140, AvatarSkills::bloodTide),
            new Skill("崩月震波", 3, 16, 36, 22, 125, AvatarSkills::collapsingWave),
            new Skill("坠星雨", 3, 16, 44, 22, 130, AvatarSkills::meteorRain),
            new Skill("虚空坍缩", 3, 22, 32, 20, 125, AvatarSkills::voidCollapse),
            new Skill("终焉月轮", 3, 26, 34, 24, 145, AvatarSkills::finalWheel));

    private static void newMoonSlash(Context c) {
        c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 1.15F);
        c.warnLine(SWORD, c.origin(), 9.0F, 0.9F, c.aim(), c.telegraph());
        c.hit(SWORD, c.origin(), 0.0F, 9.0F, 0.9F, c.aim(),
                c.telegraph(), c.window(), 12.0F);
    }

    private static void shatteredRing(Context c) {
        c.sound(SoundEvents.EVOKER_FANGS_ATTACK, 1.2F, 0.75F);
        c.warnRing(c.origin(), 4.5F, c.telegraph());
        c.hit(RING, c.origin(), 4.5F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 9.0F);
    }

    private static void starSeeker(Context c) {
        c.sound(SoundEvents.WITHER_SHOOT, 0.9F, 1.6F);
        Vec3 velocity = Context.forward(c.aim()).scale(0.35D);
        c.warnLine(SWORD, c.origin(), 2.6F, 0.8F, c.aim(), c.telegraph());
        c.hit(SWORD, c.eye(), 0.0F, 2.6F, 0.8F, c.aim(),
                c.telegraph(), c.window(), 11.0F, velocity);
    }

    private static void umbralPillar(Context c) {
        c.sound(SoundEvents.EVOKER_CAST_SPELL, 1.2F, 0.8F);
        Vec3 at = c.targetFeet();
        c.warnRing(at, 2.2F, c.telegraph());
        c.hit(PILLAR, at, 2.2F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 13.0F);
    }

    private static void gravityMaelstrom(Context c) {
        c.sound(SoundEvents.WITHER_SPAWN, 0.7F, 0.6F);
        c.warnRing(c.origin(), 6.0F, c.telegraph());
        c.hit(VORTEX, c.origin(), 6.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 8.0F);
    }

    private static void moonScaleNova(Context c) {
        c.sound(SoundEvents.BEACON_ACTIVATE, 1.0F, 1.4F);
        c.warnRing(c.origin(), 5.0F, c.telegraph());
        c.hit(NOVA, c.origin(), 5.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 10.0F);
    }

    private static void twinCrescent(Context c) {
        c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, 0.9F);
        Vec3 side = Context.right(c.aim());
        for (int lane = -1; lane <= 1; lane += 2) {
            Vec3 from = c.origin().add(side.scale(lane * 1.8D));
            c.warnLine(SWORD, from, 8.0F, 0.8F, c.aim(), c.telegraph());
            c.hit(SWORD, from, 0.0F, 8.0F, 0.8F, c.aim(),
                    c.telegraph(), c.window(), 7.0F);
        }
    }

    private static void returningBlade(Context c) {
        c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F);
        float yaw = c.aim();
        Vec3 dir = Context.forward(yaw);
        Vec3 back = c.eye().add(dir.scale(9.0D));
        c.warnLine(SWORD, c.origin(), 3.0F, 0.9F, yaw, c.telegraph());
        c.warnLine(SWORD, back, 3.0F, 0.9F, yaw + 180.0F, c.telegraph() + 6);
        c.hit(SWORD, c.eye(), 0.0F, 3.0F, 0.9F, yaw,
                c.telegraph(), c.telegraph() + 8, 6.0F, dir.scale(0.32D));
        c.hit(SWORD, back, 0.0F, 3.0F, 0.9F, yaw + 180.0F,
                c.telegraph() + 6, c.window(), 6.0F, dir.scale(-0.3D));
    }

    private static void earthfurrow(Context c) {
        c.sound(SoundEvents.RAVAGER_ROAR, 1.4F, 0.7F);
        Vec3 dir = Context.forward(c.aim());
        float[] distances = {2.0F, 6.0F, 10.0F};
        int[] starts = {16, 24, 32};
        for (int i = 0; i < distances.length; i++) {
            Vec3 at = c.origin().add(dir.scale(distances[i]));
            c.warnLine(WALL, at, 3.0F, 2.2F, c.aim(), starts[i]);
            c.hit(WALL, at, 0.0F, 3.0F, 2.2F, c.aim(),
                    starts[i], starts[i] + 6, 5.0F);
        }
    }

    private static void ringBladeSeal(Context c) {
        c.sound(SoundEvents.EVOKER_PREPARE_SUMMON, 1.3F, 1.1F);
        Vec3 at = c.lead(6.0D);
        c.warnRing(at, 7.0F, c.telegraph());
        c.hit(RING, at, 7.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 10.0F);
    }

    private static void frostSpikes(Context c) {
        c.sound(SoundEvents.GLASS_BREAK, 1.5F, 0.8F);
        Vec3 center = c.lead(4.0D);
        for (int i = 0; i < 3; i++) {
            double angle = Math.PI * 2.0D * i / 3.0D;
            Vec3 at = center.add(Math.cos(angle) * 1.4D, 0.0D, Math.sin(angle) * 1.4D);
            c.warnRing(at, 2.4F, c.telegraph());
            c.hit(PILLAR, at, 2.4F, 0.0F, 0.0F, 0.0F,
                    c.telegraph(), c.window(), 3.5F);
        }
    }

    private static void fullMoonFlare(Context c) {
        c.sound(SoundEvents.BLAZE_SHOOT, 1.2F, 0.9F);
        Vec3 at = c.targetFeet();
        c.warnRing(at, 4.0F, c.telegraph());
        c.hit(FIELD, at, 4.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 9.0F);
    }

    private static void moonTorrent(Context c) {
        c.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 1.1F);
        float[] offsets = {-18.0F, 0.0F, 18.0F};
        int[] starts = {14, 22, 30};
        for (int i = 0; i < offsets.length; i++) {
            float lane = c.aim() + offsets[i];
            c.warnLine(BEAM, c.origin(), 20.0F, 1.3F, lane, starts[i]);
            c.hit(BEAM, c.origin(), 0.0F, 20.0F, 1.3F, lane,
                    starts[i], starts[i] + 6, 5.5F);
        }
    }

    private static void starfall(Context c) {
        c.sound(SoundEvents.WITHER_SHOOT, 1.3F, 0.7F);
        Vec3 center = c.lead(4.0D);
        Vec3 side = Context.right(c.aim());
        Vec3 ahead = Context.forward(c.aim());
        Vec3[] offsets = {Vec3.ZERO, side.scale(3.5D), ahead.scale(-3.5D)};
        int[] starts = {12, 20, 28};
        for (int i = 0; i < offsets.length; i++) {
            Vec3 at = center.add(offsets[i]);
            c.warnRing(at, 2.6F, starts[i]);
            c.hit(METEOR, at, 2.6F, 0.0F, 0.0F, 0.0F,
                    starts[i], starts[i] + 4, 8.0F);
        }
    }

    private static void hallowedShockwave(Context c) {
        c.sound(SoundEvents.BEACON_ACTIVATE, 1.4F, 0.8F);
        c.warnRing(c.origin(), 6.0F, 16);
        c.warnRing(c.origin(), 10.0F, 26);
        c.hit(NOVA, c.origin(), 6.0F, 0.0F, 0.0F, 0.0F, 16, 20, 8.0F);
        c.hit(NOVA, c.origin(), 10.0F, 0.0F, 0.0F, 0.0F, 26, 30, 8.0F);
    }

    private static void lightCage(Context c) {
        c.sound(SoundEvents.EVOKER_CAST_SPELL, 1.4F, 0.7F);
        Vec3 center = c.targetFeet();
        for (int i = 0; i < 4; i++) {
            double angle = Math.PI / 4.0D + Math.PI / 2.0D * i;
            Vec3 at = center.add(Math.cos(angle) * 3.2D, 0.0D, Math.sin(angle) * 3.2D);
            c.warnRing(at, 1.8F, c.telegraph());
            c.hit(PILLAR, at, 1.8F, 0.0F, 0.0F, 0.0F,
                    c.telegraph(), c.telegraph() + 6, 5.0F);
        }
        c.warnRing(center, 3.0F, c.telegraph() + 8);
        c.hit(PILLAR, center, 3.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph() + 8, c.window(), 10.0F);
    }

    private static void stasisVortex(Context c) {
        c.sound(SoundEvents.WITHER_SPAWN, 0.9F, 0.7F);
        Vec3 at = c.targetFeet();
        c.warnRing(at, 7.0F, c.telegraph());
        c.hit(VORTEX, at, 7.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 11.0F);
    }

    private static void moonScarField(Context c) {
        c.sound(SoundEvents.GLASS_BREAK, 1.6F, 0.6F);
        Vec3 at = c.lead(8.0D);
        c.warnRing(at, 5.5F, c.telegraph());
        c.hit(FIELD, at, 5.5F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 11.0F);
    }

    private static void bloodMoonMeteor(Context c) {
        c.sound(SoundEvents.RAVAGER_ROAR, 1.6F, 0.6F);
        Vec3 at = c.targetFeet();
        c.warnRing(at, 3.0F, c.telegraph());
        c.hit(METEOR, at, 3.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 19.0F);
    }

    private static void twinMoonCleave(Context c) {
        c.sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.5F, 0.8F);
        for (int lane = -1; lane <= 1; lane += 2) {
            float yaw = c.aim() + lane * 25.0F;
            c.warnLine(SWORD, c.origin(), 14.0F, 1.2F, yaw, c.telegraph());
            c.hit(SWORD, c.origin(), 0.0F, 14.0F, 1.2F, yaw,
                    c.telegraph(), c.window(), 9.0F);
        }
    }

    private static void bloodTide(Context c) {
        c.sound(SoundEvents.WITHER_SPAWN, 1.2F, 0.5F);
        c.warnRing(c.origin(), 9.0F, c.telegraph());
        c.hit(VORTEX, c.origin(), 9.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 13.0F);
    }

    private static void collapsingWave(Context c) {
        c.sound(SoundEvents.BEACON_ACTIVATE, 1.6F, 0.6F);
        float[] radii = {5.0F, 9.0F, 13.0F};
        int[] starts = {16, 24, 32};
        for (int i = 0; i < radii.length; i++) {
            c.warnRing(c.origin(), radii[i], starts[i]);
            c.hit(NOVA, c.origin(), radii[i], 0.0F, 0.0F, 0.0F,
                    starts[i], starts[i] + 4, 5.0F);
        }
    }

    private static void meteorRain(Context c) {
        c.sound(SoundEvents.BLAZE_SHOOT, 1.4F, 0.7F);
        Vec3 center = c.targetFeet();
        int[] starts = {16, 24, 32, 40};
        for (int i = 0; i < starts.length; i++) {
            Vec3 at = center;
            if (i > 0) {
                double angle = c.nextDouble() * Math.PI * 2.0D;
                double radius = 4.0D + c.nextDouble() * 8.0D;
                at = center.add(Math.cos(angle) * radius, 0.0D, Math.sin(angle) * radius);
            }
            c.warnRing(at, 2.4F, starts[i]);
            c.hit(METEOR, at, 2.4F, 0.0F, 0.0F, 0.0F,
                    starts[i], starts[i] + 4, 8.0F);
        }
    }

    private static void voidCollapse(Context c) {
        c.sound(SoundEvents.GLASS_BREAK, 1.9F, 0.5F);
        Vec3 at = c.lead(4.0D);
        c.warnRing(at, 6.0F, c.telegraph());
        c.hit(FIELD, at, 6.0F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 14.0F);
    }

    private static void finalWheel(Context c) {
        c.sound(SoundEvents.WARDEN_SONIC_BOOM, 1.8F, 0.7F);
        Vec3 center = c.targetFeet();
        c.warnRing(center, 3.2F, c.telegraph());
        c.hit(PILLAR, center, 3.2F, 0.0F, 0.0F, 0.0F,
                c.telegraph(), c.window(), 13.0F);
        for (int i = 0; i < 6; i++) {
            double angle = Math.PI * 2.0D * i / 6.0D;
            Vec3 at = center.add(Math.cos(angle) * 7.0D, 0.0D, Math.sin(angle) * 7.0D);
            c.warnRing(at, 1.2F, c.telegraph());
            c.hit(PILLAR, at, 1.2F, 0.0F, 0.0F, 0.0F,
                    c.telegraph(), c.window(), 4.0F);
        }
    }

    private AvatarSkills() {
    }
}
