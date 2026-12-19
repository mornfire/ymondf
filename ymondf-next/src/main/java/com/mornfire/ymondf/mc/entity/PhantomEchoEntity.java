package com.mornfire.ymondf.mc.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class PhantomEchoEntity extends Entity {
    public static final int VARIANT_PLAYER = 0;
    public static final int VARIANT_MONSTER = 1;

    private static final EntityDataAccessor<Integer> DATA_VARIANT =
            SynchedEntityData.defineId(PhantomEchoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(PhantomEchoEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFE =
            SynchedEntityData.defineId(PhantomEchoEntity.class, EntityDataSerializers.INT);

    private Vec3 drift = Vec3.ZERO;

    public PhantomEchoEntity(EntityType<? extends PhantomEchoEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
        this.setInvulnerable(true);
        this.setSilent(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_VARIANT, VARIANT_PLAYER);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_LIFE, 80);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            return;
        }
        setAge(getAge() + 1);
        if (!this.drift.equals(Vec3.ZERO)) {
            setPos(getX() + this.drift.x, getY() + this.drift.y, getZ() + this.drift.z);
        }
        if (getAge() > getLife()) {
            discard();
        }
    }

    public float fade() {
        float life = Math.max(1, getLife());
        float age = getAge();
        float in = Math.min(1.0F, age / (life * 0.2F));
        float out = Math.min(1.0F, (life - age) / (life * 0.3F));
        return Math.max(0.0F, Math.min(in, out));
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 65536.0D;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("Variant", getVariant());
        tag.putInt("Age", getAge());
        tag.putInt("Life", getLife());
        tag.putDouble("DriftX", this.drift.x);
        tag.putDouble("DriftY", this.drift.y);
        tag.putDouble("DriftZ", this.drift.z);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setVariant(tag.getInt("Variant"));
        setAge(tag.getInt("Age"));
        setLife(tag.getInt("Life"));
        this.drift = new Vec3(tag.getDouble("DriftX"), tag.getDouble("DriftY"),
                tag.getDouble("DriftZ"));
    }

    public int getVariant() {
        return this.getEntityData().get(DATA_VARIANT);
    }

    public void setVariant(int variant) {
        this.getEntityData().set(DATA_VARIANT, variant);
    }

    public int getAge() {
        return this.getEntityData().get(DATA_AGE);
    }

    public void setAge(int age) {
        this.getEntityData().set(DATA_AGE, age);
    }

    public int getLife() {
        return Math.max(1, this.getEntityData().get(DATA_LIFE));
    }

    public void setLife(int life) {
        this.getEntityData().set(DATA_LIFE, Math.max(1, life));
    }

    public void setDrift(Vec3 drift) {
        this.drift = drift;
    }
}
