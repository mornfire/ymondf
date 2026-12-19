package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.content.quest.QuestCatalog;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.combat.WindlessBar;
import com.mornfire.ymondf.mc.combat.WindlessFight;
import com.mornfire.ymondf.mc.combat.WindlessRewards;
import com.mornfire.ymondf.mc.combat.WindlessSkills;
import com.mornfire.ymondf.mc.combat.WindlessSkills2;
import com.mornfire.ymondf.mc.combat.WindlessTwoPhase;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

public class WindlessEntity extends Mob {

    public static final float MAX_HEALTH = 1000.0F;

    public static final float HIT_CAP = 30.0F;

    public static final int PHASE_ONE_TICKS = 20 * 60 * 15;

    public static final double COMBAT_RADIUS = 64.0D;

    private static final double BOSS_BAR_RANGE = 96.0D;

    private static final double PUSH_STRENGTH = 0.024D;

    private static final double BURST_DEFAULT = 1.35D;

    private static final double PUSH_RADIUS = 18.0D;

    private static final int ANNOUNCE_INTERVAL = 40;

    private static final double CORE_RING = 16.0D;
    private static final double CORE_HEIGHT = 1.5D;

    private static final double CORE_SEARCH_RADIUS = 80.0D;

    private static final double FIELD_SPREAD = 20.0D;

    private static final EntityDataAccessor<Boolean> DATA_PHASE =
            SynchedEntityData.defineId(WindlessEntity.class, EntityDataSerializers.BOOLEAN);

    private final WindlessFight fight = new WindlessFight(condenseTicks());
    private final WindlessTwoPhase twoPhase = new WindlessTwoPhase();
    private final WindlessBar bar = new WindlessBar();
    private final List<WindCoreEntity> cores = new ArrayList<>();
    private final Map<UUID, Integer> lastAnnounce = new HashMap<>();

    private int phaseOneTicks;
    private boolean phaseTwo;
    private double phaseTwoStart = 1.0D;
    private double phaseTwoCeil = 1.0D;
    private double arenaY = Double.NaN;
    private Vec3 eye = Vec3.ZERO;
    private int lastSkillIndex = -1;

    private float storedBonus;

    private int skillCooldown = 20 * 6;
    private int nextSkill;

    public WindlessEntity(EntityType<? extends WindlessEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = true;
        this.setNoGravity(true);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    public boolean phaseTwo() {
        return this.phaseTwo;
    }

    public boolean syncedPhaseTwo() {
        return this.getEntityData().get(DATA_PHASE);
    }

    public void setPhaseTwo(boolean value) {
        this.phaseTwo = value;
        this.getEntityData().set(DATA_PHASE, value);
    }

    public void setArenaY(double value) {
        this.arenaY = value;
    }

    public double arenaY() {
        if (Double.isNaN(this.arenaY)) {
            return this.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    this.blockPosition().getX(), this.blockPosition().getZ());
        }
        return this.arenaY;
    }

    public void expose() {
        this.fight.expose();
    }

    public WindlessFight.Beat beat() {
        return this.fight.beat();
    }

    public WindlessTwoPhase twoPhase() {
        return this.twoPhase;
    }

    public float storedBonus() {
        float value = this.storedBonus;
        this.storedBonus = 0.0F;
        return value;
    }

    public void addStoredBonus(float value) {
        this.storedBonus = Math.min(60.0F, this.storedBonus + value);
    }

    public void forceAllCharging(boolean value) {
        for (WindCoreEntity core : this.cores) {
            core.setCharging(value);
        }
    }

    public void shrinkEye(double factor) {
        this.twoPhase.shrinkEye(factor);
    }

    private static TickScheduler scheduler() {
        return YmondfMod.services().find(TickScheduler.class).orElse(null);
    }

    public int lastSkillIndex() {
        return this.lastSkillIndex;
    }

    public List<ServerPlayer> nearbyPlayers() {
        return nearbyPlayers(COMBAT_RADIUS);
    }

    public List<ServerPlayer> nearbyPlayers(double radius) {
        return this.level().getEntitiesOfClass(ServerPlayer.class,
                this.getBoundingBox().inflate(radius), player -> !player.isSpectator());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        this.bar.update(WindlessBar.progress(this.phaseTwo, this.getHealth(), MAX_HEALTH,
                this.phaseTwoStart, this.phaseTwoCeil));
        if (this.tickCount % 10 == 0) {
            this.bar.sync(nearbyPlayers(BOSS_BAR_RANGE));
        }
        if (this.phaseTwo) {
            tickTwoPhase(level);
        } else {
            tickFirstPhase(level);
        }
    }

    private void tickFirstPhase(ServerLevel level) {
        List<ServerPlayer> nearby = nearbyPlayers(PUSH_RADIUS);
        int sheltered = 0;
        for (ServerPlayer player : nearby) {
            if (shelteredFrom(level, player)) {
                sheltered++;
            }
        }
        WindlessFight.TickOutput out = this.fight.tick(
                new WindlessFight.TickInput(this.getHealth(), sheltered));
        if (out.changed()) {
            if (out.beat() == WindlessFight.Beat.ADVANCING) {
                announce(level, "ymondf.windless.warn.push");
            } else if (out.beat() == WindlessFight.Beat.BROKEN) {
                announce(level, out.byShelter() ? "ymondf.windless.warn.blocked"
                        : "ymondf.windless.warn.condense");
            }
        }
        pushPlayers(level, nearby);

        if (this.fight.beat() != WindlessFight.Beat.WAITING) {
            if (++this.phaseOneTicks >= PHASE_ONE_TICKS) {
                beginPhaseTwo(level);
                return;
            }
        }

        if (!this.phaseTwo && this.fight.beat() != WindlessFight.Beat.WAITING) {
            if (this.skillCooldown > 0) {
                this.skillCooldown--;
            } else {
                WindlessSkills.cast(this, level, scheduler(), this.nextSkill);
                this.nextSkill++;
                this.skillCooldown = WindlessSkills.INTERVAL_TICKS;
                this.expose();
            }
        }
    }

    private void pushPlayers(ServerLevel level, List<ServerPlayer> nearby) {
        double base = pushStrength();
        double strength = this.fight.beat() == WindlessFight.Beat.BROKEN
                ? base * 0.25D : base;
        for (ServerPlayer player : nearby) {
            if (shelteredFrom(level, player)) {
                continue;
            }
            Vec3 away = player.position().subtract(this.position());
            if (away.lengthSqr() < 0.04D) {
                away = new Vec3(1.0D, 0.0D, 0.0D);
            }
            double distance = Math.sqrt(away.lengthSqr());
            double falloff = Mth.clamp(1.0D - (distance / PUSH_RADIUS) * 0.6D, 0.4D, 1.0D);
            Vec3 dir = away.normalize();
            double finalStrength = strength * falloff;
            player.push(dir.x * finalStrength, 0.02D, dir.z * finalStrength);
            player.hurtMarked = true;
        }
    }

    private boolean shelteredFrom(ServerLevel level, ServerPlayer player) {
        return level.clip(new ClipContext(player.getEyePosition(), this.getEyePosition(),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType()
                == HitResult.Type.BLOCK;
    }

    private void beginPhaseTwo(ServerLevel level) {
        this.phaseTwoStart = Mth.clamp(this.getHealth() / MAX_HEALTH, 0.001F, 1.0F);
        this.phaseTwoCeil = 0.5D + 0.5D * this.phaseTwoStart;
        setPhaseTwo(true);
        this.twoPhase.begin();
        this.cores.clear();
        for (int slot = 0; slot < WindlessTwoPhase.CORE_COUNT; slot++) {
            WindCoreEntity core = ModWindlessEntities.CORE.get().create(level);
            if (core == null) {
                continue;
            }
            Vec3 at = corePosition(slot);
            core.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            core.bind(this.getUUID(), slot);
            core.setCharging(slot == 0);
            level.addFreshEntity(core);
            this.cores.add(core);
        }
        this.eye = new Vec3(this.getX(), arenaY() + 1.5D, this.getZ());
        announce(level, "ymondf.windless.phase2.begin");
    }

    private Vec3 corePosition(int slot) {
        double angle = Math.PI * 2.0D * slot / WindlessTwoPhase.CORE_COUNT + Math.PI / 6.0D;
        return new Vec3(this.getX() + Math.cos(angle) * CORE_RING,
                arenaY() + CORE_HEIGHT,
                this.getZ() + Math.sin(angle) * CORE_RING);
    }

    private void tickTwoPhase(ServerLevel level) {
        this.cores.removeIf(core -> !core.isAlive());

        if (this.cores.isEmpty()) {
            this.cores.addAll(level.getEntitiesOfClass(WindCoreEntity.class,
                    this.getBoundingBox().inflate(CORE_SEARCH_RADIUS),
                    core -> core.isAlive() && this.getUUID().equals(core.bossId())));
        }
        WindlessTwoPhase.TickOutput out = this.twoPhase.tick(
                new WindlessTwoPhase.TickInput(this.position().distanceTo(this.eye),
                        this.cores.size()));
        for (WindlessTwoPhase.Command command : out.commands()) {
            switch (command) {
                case ROTATE_CORES -> rotateCores(out.activeSlot());
                case SPAWN_FIELD -> spawnField(level);
                case MOVE_EYE -> moveEye(level);
                case CAST_SKILL -> {
                    this.lastSkillIndex = out.skillIndex();
                    if (out.skillIndex() >= 0) {
                        WindlessSkills2.cast(this, level, scheduler(), out.skillIndex());
                    }
                }
            }
        }
        if (out.eyeDamage() > 0.0F) {
            for (ServerPlayer player : nearbyPlayers()) {
                if (player.position().distanceTo(this.eye) > WindlessTwoPhase.EYE_RADIUS) {
                    player.hurt(level.damageSources().magic(), out.eyeDamage());
                }
            }
        }
    }

    private void rotateCores(int activeSlot) {
        for (WindCoreEntity core : this.cores) {
            core.setCharging(core.slot() == activeSlot);
        }
    }

    private void spawnField(ServerLevel level) {
        WindFieldEntity field = ModWindlessEntities.FIELD.get().create(level);
        if (field == null) {
            return;
        }
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        double radius = 8.0D + level.random.nextDouble() * FIELD_SPREAD;
        field.moveTo(this.getX() + Math.cos(angle) * radius, arenaY(),
                this.getZ() + Math.sin(angle) * radius, 0.0F, 0.0F);
        level.addFreshEntity(field);
    }

    private void moveEye(ServerLevel level) {
        ServerPlayer target = level.getNearestPlayer(this, COMBAT_RADIUS) instanceof ServerPlayer server
                && !server.isSpectator() ? server : null;
        Vec3 base = target != null ? target.position()
                : new Vec3(this.getX(), arenaY() + 1.0D, this.getZ());
        double angle = level.random.nextDouble() * Math.PI * 2.0D;
        double distance = 8.0D + level.random.nextDouble() * 10.0D;
        this.eye = base.add(Math.cos(angle) * distance, 0.0D, Math.sin(angle) * distance);
        announce(level, "ymondf.windless.phase2.eye");
    }

    public boolean hurtFromCore(ServerPlayer player, float amount) {
        if (player == null || !this.isAlive()) {
            return false;
        }
        return super.hurt(this.damageSources().playerAttack(player),
                Mth.clamp(amount, 0.0F, HIT_CAP));
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        if (this.phaseTwo) {
            announceTo(player, "ymondf.windless.warn.shelter");
            return false;
        }
        WindlessFight.HitOutput out = this.fight.hit(
                new WindlessFight.HitInput(amount, true));
        if (!out.accepted()) {
            announceTo(player, "ymondf.windless.warn.shelter");
            return false;
        }
        boolean hurt = super.hurt(source, out.damage());
        if (hurt) {
            Vec3 from = source.getSourcePosition() == null ? this.position() : source.getSourcePosition();

            double burst = burstFactor();
            Vec3 bump = this.position().subtract(from).normalize().scale(0.35D * burst);
            this.setDeltaMovement(this.getDeltaMovement().add(bump.x, 0.1D * burst, bump.z));
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        if (this.level() instanceof ServerLevel level) {
            announce(level, "ymondf.windless.disperse");
            level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.0D, this.getZ(),
                    90, 3.0D, 2.0D, 3.0D, 0.28D);
            QuestCatalog quests = YmondfMod.services().find(QuestCatalog.class).orElse(null);
            WindlessRewards.markWindlessDefeated(level, source, quests);
        }
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bar.dispose();
        for (WindCoreEntity core : this.cores) {
            core.discard();
        }
        this.cores.clear();
        super.remove(reason);
    }

    @Override
    public void onRemovedFromLevel() {
        this.bar.dispose();
        super.onRemovedFromLevel();
    }

    private void announce(ServerLevel level, String key) {
        for (ServerPlayer player : nearbyPlayers()) {
            announceTo(player, key);
        }
    }

    private void announceTo(ServerPlayer player, String key) {
        int previous = this.lastAnnounce.getOrDefault(player.getUUID(), -ANNOUNCE_INTERVAL);
        if (this.tickCount - previous < ANNOUNCE_INTERVAL) {
            return;
        }
        this.lastAnnounce.put(player.getUUID(), this.tickCount);
        player.displayClientMessage(Component.translatable(key), true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putBoolean("PhaseTwo", this.phaseTwo);
        tag.putInt("PhaseOneTicks", this.phaseOneTicks);
        tag.putDouble("PhaseTwoStart", this.phaseTwoStart);
        tag.putDouble("PhaseTwoCeil", this.phaseTwoCeil);
        tag.putDouble("ArenaY", this.arenaY);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.phaseOneTicks = tag.getInt("PhaseOneTicks");
        if (tag.contains("PhaseTwoStart")) {
            this.phaseTwoStart = tag.getDouble("PhaseTwoStart");
        }
        if (tag.contains("PhaseTwoCeil")) {
            this.phaseTwoCeil = tag.getDouble("PhaseTwoCeil");
        }
        if (tag.contains("ArenaY")) {
            this.arenaY = tag.getDouble("ArenaY");
        }
        if (tag.getBoolean("PhaseTwo")) {
            setPhaseTwo(true);

            if (this.phaseTwoStart <= 0.0D) {
                this.phaseTwoStart = Mth.clamp(this.getHealth() / MAX_HEALTH, 0.001F, 1.0F);
            }
            if (this.phaseTwoCeil <= 0.0D) {
                this.phaseTwoCeil = 0.5D + 0.5D * this.phaseTwoStart;
            }
            this.twoPhase.begin();
        }
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean displayFireAnimation() {
        return false;
    }

    private static double pushStrength() {
        try {
            return YmondfConfig.WINDLESS_PUSH.get();
        } catch (RuntimeException ignored) {
            return PUSH_STRENGTH;
        }
    }

    private static int condenseTicks() {
        try {
            return YmondfConfig.WINDLESS_CONDENSE.get();
        } catch (RuntimeException ignored) {
            return WindlessFight.CONDENSE_TICKS;
        }
    }

    private static double burstForce() {
        try {
            return YmondfConfig.WINDLESS_BURST.get();
        } catch (RuntimeException ignored) {
            return BURST_DEFAULT;
        }
    }

    private static double burstFactor() {
        return burstForce() / BURST_DEFAULT;
    }
}
