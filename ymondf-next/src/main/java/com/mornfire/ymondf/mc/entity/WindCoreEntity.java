package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.combat.WindlessTwoPhase;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

public class WindCoreEntity extends Mob {
    private static final double SEARCH_RADIUS = 4.5D * 20.0D;

    private static final EntityDataAccessor<Boolean> DATA_CHARGING =
            SynchedEntityData.defineId(WindCoreEntity.class, EntityDataSerializers.BOOLEAN);

    private int slot;
    private boolean charging;
    private UUID bossId;

    public WindCoreEntity(EntityType<? extends WindCoreEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 1000.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    public void bind(UUID bossId, int slot) {
        this.bossId = bossId;
        this.slot = slot;
    }

    public UUID bossId() {
        return this.bossId;
    }

    public int slot() {
        return this.slot;
    }

    public void setCharging(boolean value) {
        this.charging = value;
        this.getEntityData().set(DATA_CHARGING, value);
    }

    public boolean charging() {
        return this.charging;
    }

    public boolean syncedCharging() {
        return this.getEntityData().get(DATA_CHARGING);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }

        if (this.charging) {
            level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.2D, this.getZ(),
                    6, 0.4D, 0.6D, 0.4D, 0.01D);
        } else {
            level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 1.2D, this.getZ(),
                    2, 0.4D, 0.4D, 0.4D, 0.0D);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer player)) {
            return false;
        }
        if (!(this.level() instanceof ServerLevel level)) {
            return false;
        }
        WindlessEntity boss = boss(level);
        if (boss == null) {
            return false;
        }

        WindlessTwoPhase.CoreHitResult result = boss.twoPhase()
                .hitCore(new WindlessTwoPhase.CoreHit(this.charging));
        if (!result.forwardToBoss()) {
            if (result.dormantHint()) {
                player.displayClientMessage(
                        Component.translatable("ymondf.windless.core.dormant"), true);
            }
            return false;
        }

        if (!boss.hurtFromCore(player, amount)) {
            return false;
        }
        level.playSound(null, this.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.PLAYERS, 1.0F, 1.3F);
        level.sendParticles(ParticleTypes.END_ROD, this.getX(), this.getY() + 1.0D, this.getZ(),
                10, 0.5D, 0.6D, 0.5D, 0.03D);
        return false;
    }

    private WindlessEntity boss(ServerLevel level) {
        if (this.bossId == null) {
            return null;
        }
        return level.getEntitiesOfClass(WindlessEntity.class,
                        AABB.ofSize(this.position(), SEARCH_RADIUS, SEARCH_RADIUS, SEARCH_RADIUS))
                .stream()
                .filter(entity -> entity.getUUID().equals(this.bossId))
                .findFirst().orElse(null);
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_CHARGING, false);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Slot", this.slot);
        tag.putBoolean("Charging", this.charging);
        if (this.bossId != null) {
            tag.putUUID("BossId", this.bossId);
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.slot = tag.getInt("Slot");
        setCharging(tag.getBoolean("Charging"));
        if (tag.hasUUID("BossId")) {
            this.bossId = tag.getUUID("BossId");
        }
    }
}
