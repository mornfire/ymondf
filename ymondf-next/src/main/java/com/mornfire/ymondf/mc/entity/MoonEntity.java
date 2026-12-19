package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.combat.MoonBar;
import com.mornfire.ymondf.mc.combat.MoonDefeatedEvent;
import com.mornfire.ymondf.mc.combat.MoonPhases;
import com.mornfire.ymondf.mc.combat.MoonResonance;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;

public class MoonEntity extends Entity {
    public static final String SUMMON_TAG = "ymondf_arena_moon";
    public static final int TRANSITION_TICKS = 60;
    public static final int HIT_FLASH_TICKS = 8;

    public static final int DEATH_TICKS = 90;

    private static final int SPAWN_INTERVAL = 48;
    private static final int MOB_CAP = 14;
    private static final double SPAWN_MIN_RADIUS = 6.0D;
    private static final double SPAWN_MAX_RADIUS = 24.0D;

    private static final double BOSS_BAR_RANGE = 96.0D;

    private static final int BAR_SYNC_INTERVAL = 10;

    private static final int RESONANCE_PULSE = 10;

    private static final double AVATAR_SCAN = 128.0D;

    private static final EntityType<?>[] NEW_MOON_MOBS = {
            EntityType.ZOMBIE, EntityType.SKELETON, EntityType.SPIDER, EntityType.CREEPER};
    private static final EntityType<?>[] FIRST_QUARTER_MOBS = {
            EntityType.BLAZE, EntityType.WITHER_SKELETON, EntityType.ENDERMAN,
            EntityType.MAGMA_CUBE};
    private static final EntityType<?>[] FULL_MOON_MOBS = {
            EntityType.STRAY, EntityType.WITCH, EntityType.PHANTOM};
    private static final EntityType<?>[] LAST_QUARTER_MOBS = {
            EntityType.WITHER_SKELETON, EntityType.BLAZE, EntityType.ENDERMAN,
            EntityType.ZOMBIFIED_PIGLIN};

    private static final EntityDataAccessor<Float> DATA_PROGRESS =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_TRANSITION =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_HIT =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_DEFEATED =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> DATA_DEATH =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.INT);

    private static final EntityDataAccessor<Boolean> DATA_AVATAR_SPAWNED =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Integer> DATA_SLAM =
            SynchedEntityData.defineId(MoonEntity.class, EntityDataSerializers.INT);

    private static final Map<ResourceKey<Level>, MoonEntity> ACTIVE = new ConcurrentHashMap<>();

    private final List<UUID> summons = new ArrayList<>();
    private final List<UUID> fading = new ArrayList<>();

    private final MoonResonance resonance = new MoonResonance();

    private final List<Mob> resonanceWatch = new ArrayList<>();
    private final MoonBar bar = new MoonBar();
    private int spawnTimer;
    private int fadeTimer;

    public MoonEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static MoonEntity active() {
        return ACTIVE.values().stream().findFirst().orElse(null);
    }

    public static MoonEntity active(Level level) {
        return ACTIVE.get(level.dimension());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PROGRESS, 1.0F);
        builder.define(DATA_TRANSITION, 0);
        builder.define(DATA_HIT, 0);
        builder.define(DATA_DEFEATED, false);
        builder.define(DATA_DEATH, 0);
        builder.define(DATA_AVATAR_SPAWNED, false);
        builder.define(DATA_SLAM, 0);
    }

    public float getProgress() {
        return this.getEntityData().get(DATA_PROGRESS);
    }

    public void setProgress(float progress) {
        this.getEntityData().set(DATA_PROGRESS, Mth.clamp(progress, 0.0F, 1.0F));
    }

    public MoonPhases phase() {
        return MoonPhases.of(getProgress());
    }

    public boolean isDefeated() {
        return this.getEntityData().get(DATA_DEFEATED);
    }

    public boolean isDying() {
        return this.getEntityData().get(DATA_DEATH) > 0;
    }

    public boolean avatarSpawned() {
        return this.getEntityData().get(DATA_AVATAR_SPAWNED);
    }

    public void markAvatarSpawned() {
        this.getEntityData().set(DATA_AVATAR_SPAWNED, true);
    }

    public int slamTicks() {
        return this.getEntityData().get(DATA_SLAM);
    }

    public void beginSlam() {
        this.getEntityData().set(DATA_SLAM, 40);
    }

    public int hitFlash() {
        return this.getEntityData().get(DATA_HIT);
    }

    public int getTransitionTicks() {
        return this.getEntityData().get(DATA_TRANSITION);
    }

    public float deathProgress(float partialTick) {
        int remaining = this.getEntityData().get(DATA_DEATH);
        if (remaining <= 0) {
            return 0.0F;
        }
        return Mth.clamp((DEATH_TICKS - remaining + partialTick) / (float) DEATH_TICKS,
                0.0F, 1.0F);
    }

    public float transitionBlend(float partialTick) {
        int remaining = getTransitionTicks();
        if (remaining <= 0) {
            return 1.0F;
        }
        return Mth.clamp((TRANSITION_TICKS - remaining + partialTick) / (float) TRANSITION_TICKS,
                0.0F, 1.0F);
    }

    public void strike(float amount) {
        if (this.level().isClientSide() || isDefeated() || isDying()) {
            return;
        }
        this.getEntityData().set(DATA_HIT, HIT_FLASH_TICKS);
        damage(amount);
    }

    public void damage(float amount) {
        if (this.level().isClientSide() || isDefeated() || isDying() || amount <= 0.0F) {
            return;
        }
        MoonPhases before = phase();
        setProgress(getProgress() - amount);
        if (getProgress() <= 0.0F) {
            setProgress(0.0F);
            defeat();
            return;
        }
        MoonPhases after = phase();
        if (after != before) {
            beginTransition();
        }
    }

    private void beginTransition() {
        this.getEntityData().set(DATA_TRANSITION, TRANSITION_TICKS);
        this.fadeTimer = TRANSITION_TICKS;
        this.spawnTimer = 0;

        this.resonanceWatch.clear();
        this.fading.addAll(this.summons);
        this.summons.clear();

    }

    private void defeat() {
        if (isDefeated() || isDying()) {
            return;
        }
        this.getEntityData().set(DATA_DEATH, DEATH_TICKS);

        this.resonance.cancel();
        this.resonanceWatch.clear();
        if (this.level() instanceof ServerLevel level) {
            List<UUID> leaving = new ArrayList<>(this.summons);
            leaving.addAll(this.fading);
            for (UUID id : leaving) {
                Entity summon = level.getEntity(id);
                if (summon != null) {
                    summon.discard();
                }
            }
            for (var player : level.players()) {
                player.playNotifySound(SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 3.0F, 0.35F);
            }
        }
        this.summons.clear();
        this.fading.clear();
        ACTIVE.remove(this.level().dimension(), this);
        NeoForge.EVENT_BUS.post(new MoonDefeatedEvent(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        tickBar();
        int flash = this.getEntityData().get(DATA_HIT);
        if (flash > 0) {
            this.getEntityData().set(DATA_HIT, flash - 1);
        }
        int slam = this.getEntityData().get(DATA_SLAM);
        if (slam > 0) {
            this.getEntityData().set(DATA_SLAM, slam - 1);
        }
        int death = this.getEntityData().get(DATA_DEATH);
        if (death > 0) {

            int next = death - 1;
            this.getEntityData().set(DATA_DEATH, next);
            if (next <= 0) {
                this.getEntityData().set(DATA_DEFEATED, true);
            }
            return;
        }
        if (isDefeated()) {
            return;
        }
        ACTIVE.put(this.level().dimension(), this);
        if (this.level() instanceof ServerLevel level) {
            tickTransition(level);
            tickSummons(level);
            tickResonance(level);
        }
    }

    private void tickBar() {
        if (isDying() || isDefeated()) {
            this.bar.dispose();
            return;
        }
        this.bar.update(getProgress(), MoonBar.color(phase()));
        if (this.tickCount % BAR_SYNC_INTERVAL == 0) {
            this.bar.sync(nearbyBarPlayers());
        }
    }

    private List<ServerPlayer> nearbyBarPlayers() {
        return this.level().getEntitiesOfClass(ServerPlayer.class,
                this.getBoundingBox().inflate(BOSS_BAR_RANGE), player -> !player.isSpectator());
    }

    private void tickTransition(ServerLevel level) {
        if (this.fadeTimer <= 0) {
            return;
        }
        int interval = Math.max(1, TRANSITION_TICKS / (MoonPhases.BATCH + 2));
        if (this.fadeTimer % interval == 0) {
            if (!this.fading.isEmpty()) {
                Entity leaving = level.getEntity(this.fading.remove(0));
                if (leaving != null) {
                    leaving.discard();
                }
            }
            if (this.summons.size() < MOB_CAP) {
                spawnSummon(level, pickSummon());
            }
        }
        this.fadeTimer--;
        if (this.fadeTimer <= 0) {
            for (UUID id : this.fading) {
                Entity leaving = level.getEntity(id);
                if (leaving != null) {
                    leaving.discard();
                }
            }
            this.fading.clear();
        }
    }

    private void tickSummons(ServerLevel level) {
        this.summons.removeIf(id -> level.getEntity(id) == null);
        if (this.fadeTimer > 0) {
            return;
        }
        if (++this.spawnTimer < SPAWN_INTERVAL) {
            return;
        }
        this.spawnTimer = 0;
        if (this.summons.size() >= MOB_CAP) {
            return;
        }
        if (level.random.nextFloat() < 0.9F) {
            spawnSummon(level, pickSummon());
        }
    }

    private EntityType<?> pickSummon() {
        MoonPhases phase = phase();
        if (phase != MoonPhases.NEW_MOON) {
            float roll = this.random.nextFloat();
            if (roll < 0.30F) {
                return ModArenaEntities.SHADE.get();
            }
            if (roll < 0.55F) {
                return ModArenaEntities.HUSK.get();
            }
        }
        EntityType<?>[] table = switch (phase) {
            case NEW_MOON -> NEW_MOON_MOBS;
            case FIRST_QUARTER -> FIRST_QUARTER_MOBS;
            case FULL_MOON -> FULL_MOON_MOBS;
            case LAST_QUARTER -> LAST_QUARTER_MOBS;
        };
        return table[this.random.nextInt(table.length)];
    }

    private void spawnSummon(ServerLevel level, EntityType<?> type) {
        if (type == null) {
            return;
        }
        for (int attempt = 0; attempt < 8; attempt++) {
            double angle = level.random.nextDouble() * Math.PI * 2.0D;
            double radius = SPAWN_MIN_RADIUS
                    + level.random.nextDouble() * (SPAWN_MAX_RADIUS - SPAWN_MIN_RADIUS);
            int x = (int) Math.round(Math.cos(angle) * radius);
            int z = (int) Math.round(Math.sin(angle) * radius);
            BlockPos pos = new BlockPos(x, ArenaBuilder.SURFACE_Y + 1, z);
            if (level.getBlockState(pos.below()).isAir()) {
                continue;
            }
            Entity summon = type.create(level);
            if (summon == null) {
                return;
            }
            summon.moveTo(x + 0.5D, ArenaBuilder.SURFACE_Y + 1, z + 0.5D,
                    level.random.nextFloat() * 360.0F, 0.0F);
            summon.addTag(SUMMON_TAG);
            if (summon instanceof Mob mob) {
                mob.setPersistenceRequired();
                applyBuffs(mob);
            }
            level.addFreshEntity(summon);
            this.summons.add(summon.getUUID());
            return;
        }
    }

    private void applyBuffs(Mob mob) {
        MoonPhases phase = phase();
        if (phase.strengthAmplifier() >= 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST,
                    MobEffectInstance.INFINITE_DURATION, phase.strengthAmplifier(), false, false));
        }
        if (phase.healthAmplifier() >= 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST,
                    MobEffectInstance.INFINITE_DURATION, phase.healthAmplifier(), false, false));
            mob.setHealth(mob.getMaxHealth());
        }
        if (phase.speedAmplifier() >= 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED,
                    MobEffectInstance.INFINITE_DURATION, phase.speedAmplifier(), false, false));
        }

        if (this.resonance.active()) {
            this.resonanceWatch.add(mob);
            applyResonance(mob, this.resonance.buff(), RESONANCE_PULSE + 2, true);
        }
    }

    private void tickResonance(ServerLevel level) {
        if (this.resonance.active()) {
            tickResonanceKills(level);
        }
        MoonResonance.Step step = this.resonance.tick(phase());
        switch (step) {
            case STARTED -> {

                if (avatarOnStage(level)) {
                    this.resonance.cancel();
                    return;
                }
                beginResonance(level);
            }
            case TICKING -> {
                if (this.tickCount % RESONANCE_PULSE == 0) {
                    refreshResonance();
                    resonancePulse(level);
                }
            }
            case ENDED -> endResonance(level, false);
            default -> {
            }
        }
    }

    private void beginResonance(ServerLevel level) {
        this.resonanceWatch.clear();
        MoonResonance.Buff buff = this.resonance.buff();
        for (UUID id : this.summons) {
            Entity summon = level.getEntity(id);
            if (summon instanceof Mob mob && mob.isAlive()) {
                this.resonanceWatch.add(mob);
                applyResonance(mob, buff, RESONANCE_PULSE + 2, true);
                level.sendParticles(ParticleTypes.ENCHANT, mob.getX(), mob.getY() + 0.8D,
                        mob.getZ(), 10, 0.35D, 0.6D, 0.35D, 0.05D);
            }
        }

        level.playSound(null, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z,
                SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 2.5F, 0.6F);
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, ParticleTypes.FLASH, true,
                    getX(), getY(), getZ(), 2, 0.8D, 0.8D, 0.8D, 0.0D);
            level.sendParticles(player, ParticleTypes.END_ROD, true,
                    ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y + 0.4D, ArenaBuilder.CENTER.z,
                    80, 13.0D, 0.5D, 13.0D, 0.02D);
        }
    }

    private void applyResonance(Mob mob, MoonResonance.Buff buff, int ticks, boolean empower) {
        if (buff.strength() >= 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, ticks, buff.strength(),
                    false, false));
        }
        if (buff.health() >= 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.HEALTH_BOOST, ticks, buff.health(),
                    false, false));
            if (empower) {
                mob.setHealth(mob.getMaxHealth());
            }
        }
        if (buff.speed() >= 0) {
            mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, ticks, buff.speed(),
                    false, false));
        }
    }

    private void refreshResonance() {
        MoonResonance.Buff buff = this.resonance.buff();
        for (Iterator<Mob> watch = this.resonanceWatch.iterator(); watch.hasNext(); ) {
            Mob mob = watch.next();
            if (mob.isRemoved() || !mob.isAlive()) {
                watch.remove();
                continue;
            }
            applyResonance(mob, buff, RESONANCE_PULSE + 2, false);
        }
    }

    private void tickResonanceKills(ServerLevel level) {
        for (Iterator<Mob> watch = this.resonanceWatch.iterator(); watch.hasNext(); ) {
            Mob mob = watch.next();
            if (!mob.isRemoved() && mob.isAlive()) {
                continue;
            }
            watch.remove();
            if (this.resonance.interrupt() == MoonResonance.Step.ENDED) {
                endResonance(level, true);
                return;
            }
        }
    }

    private void endResonance(ServerLevel level, boolean cut) {
        this.resonanceWatch.clear();
        if (!cut) {
            return;
        }
        level.playSound(null, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z,
                SoundEvents.GLASS_BREAK, SoundSource.NEUTRAL, 1.6F, 1.4F);
    }

    private void resonancePulse(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, ParticleTypes.END_ROD, true,
                    ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y + 0.4D, ArenaBuilder.CENTER.z,
                    10, 12.0D, 0.25D, 12.0D, 0.01D);
            level.sendParticles(player, ParticleTypes.END_ROD, true,
                    getX(), getY(), getZ(), 6, 1.2D, 1.2D, 1.2D, 0.02D);
        }
    }

    private boolean avatarOnStage(ServerLevel level) {
        for (MoonAvatarEntity avatar : level.getEntitiesOfClass(MoonAvatarEntity.class,
                getBoundingBox().inflate(AVATAR_SCAN))) {
            if (!avatar.isClone()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void remove(RemovalReason reason) {
        ACTIVE.remove(this.level().dimension(), this);
        this.bar.dispose();
        super.remove(reason);
    }

    @Override
    public void onRemovedFromLevel() {
        ACTIVE.remove(this.level().dimension(), this);
        this.bar.dispose();
        super.onRemovedFromLevel();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {

        tag.putFloat("Progress", getProgress());
        tag.putBoolean("Defeated", isDefeated());
        tag.putInt("Death", this.getEntityData().get(DATA_DEATH));
        tag.putBoolean("AvatarSpawned", avatarSpawned());
        writeUuids(tag, "Summons", this.summons);
        writeUuids(tag, "Fading", this.fading);
        tag.putInt("SpawnTimer", this.spawnTimer);

        tag.putInt("FadeTimer", this.fadeTimer);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setProgress(tag.getFloat("Progress"));
        this.getEntityData().set(DATA_DEFEATED, tag.getBoolean("Defeated"));
        this.getEntityData().set(DATA_DEATH, tag.getInt("Death"));
        this.getEntityData().set(DATA_AVATAR_SPAWNED, tag.getBoolean("AvatarSpawned"));
        readUuids(tag, "Summons", this.summons);
        readUuids(tag, "Fading", this.fading);
        this.spawnTimer = tag.getInt("SpawnTimer");
        this.fadeTimer = tag.getInt("FadeTimer");
    }

    private static void writeUuids(CompoundTag tag, String key, List<UUID> ids) {
        ListTag list = new ListTag();
        for (UUID id : ids) {
            list.add(LongTag.valueOf(id.getMostSignificantBits()));
            list.add(LongTag.valueOf(id.getLeastSignificantBits()));
        }
        tag.put(key, list);
    }

    private static void readUuids(CompoundTag tag, String key, List<UUID> into) {
        into.clear();
        ListTag list = tag.getList(key, Tag.TAG_LONG);
        for (int index = 0; index + 1 < list.size(); index += 2) {
            into.add(new UUID(((LongTag) list.get(index)).getAsLong(),
                    ((LongTag) list.get(index + 1)).getAsLong()));
        }
    }

    @Override
    public boolean isPickable() {
        return false;
    }
}
