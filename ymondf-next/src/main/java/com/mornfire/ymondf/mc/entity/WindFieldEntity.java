package com.mornfire.ymondf.mc.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class WindFieldEntity extends Entity {
    private static final double RADIUS = 5.0D;
    private static final float DAMAGE_PER_SECOND = 2.0F;
    private static final double PUSH = 0.06D;
    private static final int LIFETIME = 20 * 20;
    private static final double DRIFT = 0.05D;

    private int age;
    private final double driftX;
    private final double driftZ;

    public WindFieldEntity(EntityType<? extends WindFieldEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = false;
        this.driftX = (level.random.nextDouble() - 0.5D) * DRIFT;
        this.driftZ = (level.random.nextDouble() - 0.5D) * DRIFT;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (++this.age > LIFETIME) {
            this.discard();
            return;
        }
        this.setPos(this.getX() + this.driftX, this.getY(), this.getZ() + this.driftZ);

        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.4D, this.getZ(),
                10, RADIUS * 0.6D, 0.3D, RADIUS * 0.6D, 0.01D);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
                AABB.ofSize(this.position(), RADIUS * 2.2D, 8.0D, RADIUS * 2.2D))) {
            if (player.position().distanceTo(this.position()) > RADIUS) {
                continue;
            }
            Vec3 away = player.position().subtract(this.position()).normalize().scale(PUSH);
            player.push(away.x, 0.0D, away.z);
            player.hurtMarked = true;
            if (this.tickCount % 20 == 0) {
                player.hurt(level.damageSources().magic(), DAMAGE_PER_SECOND);
            }
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.age = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Age", this.age);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }
}
