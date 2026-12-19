package com.mornfire.ymondf.mc.entity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class WindBulletEntity extends Entity {
    private static final int LIFETIME = 20 * 8;
    private static final float BASE_DAMAGE = 1.0F;

    private static final double HIT_WIDTH = 3.0D;
    private static final double HIT_HEIGHT = 4.0D;

    private Vec3 velocity = Vec3.ZERO;
    private float bonus;
    private int color = 0xE8F0FF;
    private int age;

    public WindBulletEntity(EntityType<? extends WindBulletEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = false;
    }

    public void configure(Vec3 velocity, float globalBonus, int color) {
        this.velocity = velocity;
        this.bonus = globalBonus * 0.25F;
        this.color = color;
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
        this.setPos(this.getX() + this.velocity.x, this.getY() + this.velocity.y,
                this.getZ() + this.velocity.z);
        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY(), this.getZ(),
                1, 0.0D, 0.0D, 0.0D, 0.0D);
        AABB reach = AABB.ofSize(this.position(), HIT_WIDTH, HIT_HEIGHT, HIT_WIDTH);
        for (Player player : level.getEntitiesOfClass(Player.class, reach,
                candidate -> !candidate.isSpectator())) {
            if (reach.intersects(player.getBoundingBox())) {
                player.hurt(level.damageSources().magic(), BASE_DAMAGE + this.bonus);
                this.discard();
                return;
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

    public int elementColor() {
        return this.color;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }
}
