package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.combat.TrueDamage;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class AvatarFxEntity extends Entity {
    public static final int RING = 0;
    public static final int BEAM = 1;
    public static final int SWORD = 2;
    public static final int PILLAR = 3;
    public static final int NOVA = 4;
    public static final int VORTEX = 5;
    public static final int WALL = 6;
    public static final int METEOR = 7;
    public static final int FIELD = 8;

    private static final EntityDataAccessor<Integer> DATA_KIND =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_COLOR =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_LENGTH =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_WIDTH =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_ANGLE =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_AGE =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MAX_AGE =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_FROM =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ACTIVE_TO =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_DAMAGE =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_OWNER =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_LOCKED =
            SynchedEntityData.defineId(AvatarFxEntity.class, EntityDataSerializers.BOOLEAN);

    private final Set<UUID> hit = new HashSet<>();
    private Vec3 velocity = Vec3.ZERO;

    public AvatarFxEntity(EntityType<? extends AvatarFxEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_KIND, RING);
        builder.define(DATA_COLOR, 0xC9A7FF);
        builder.define(DATA_RADIUS, 3.0F);
        builder.define(DATA_LENGTH, 4.0F);
        builder.define(DATA_WIDTH, 0.6F);
        builder.define(DATA_ANGLE, 0.0F);
        builder.define(DATA_AGE, 0);
        builder.define(DATA_MAX_AGE, 40);
        builder.define(DATA_ACTIVE_FROM, 6);
        builder.define(DATA_ACTIVE_TO, 14);
        builder.define(DATA_DAMAGE, 0.0F);
        builder.define(DATA_OWNER, -1);
        builder.define(DATA_LOCKED, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || this.level().isClientSide()) {
            return;
        }
        int age = getAge() + 1;
        setAge(age);
        if (!this.velocity.equals(Vec3.ZERO)) {
            setPos(getX() + this.velocity.x, getY() + this.velocity.y, getZ() + this.velocity.z);
        }
        if (age >= getActiveFrom() && age <= getActiveTo()) {

            List<Player> targets = level.getEntitiesOfClass(Player.class, area(),
                    candidate -> !candidate.isSpectator() && candidate.isAlive());
            strike(level, targets);
        }
        if (age > getMaxAge()) {
            discard();
        }
    }

    private void strike(ServerLevel level, List<Player> targets) {
        float damage = getDamage();
        if (damage <= 0.0F && getKind() != VORTEX) {
            return;
        }
        Entity owner = owner(level);
        for (Player player : targets) {
            if (!contains(player.position().add(0.0D, 0.9D, 0.0D))) {
                continue;
            }
            if (getKind() == VORTEX) {
                pull(player);
                if (damage <= 0.0F) {
                    continue;
                }
            }
            if (!this.hit.add(player.getUUID())) {
                continue;
            }
            TrueDamage.hit(level, player, owner, damage);
            if (getKind() == WALL || getKind() == METEOR) {
                player.igniteForSeconds(3.0F);
            }
        }
    }

    private void pull(Player player) {
        Vec3 to = position().subtract(player.position());
        double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
        if (horizontal > 0.4D) {
            Vec3 push = new Vec3(to.x, 0.0D, to.z).normalize().scale(0.16D);
            player.setDeltaMovement(player.getDeltaMovement().add(push));
            player.hurtMarked = true;
        }
    }

    private AABB area() {
        double reach = Math.max(getRadius(), getLength()) + 2.0D;
        return new AABB(getX() - reach, getY() - 3.0D, getZ() - reach,
                getX() + reach, getY() + 10.0D, getZ() + reach);
    }

    public boolean contains(Vec3 point) {
        double dy = point.y - getY();
        if (getKind() == PILLAR) {
            return horizontal(point) <= getRadius() && dy >= -1.0D && dy <= 9.0D;
        }
        if (getKind() == BEAM || getKind() == SWORD || getKind() == WALL) {
            return segmentDistance(point) <= Math.max(0.7D, getWidth());
        }
        return horizontal(point) <= getRadius() && Math.abs(dy) <= 3.0D;
    }

    private double horizontal(Vec3 point) {
        double dx = point.x - getX();
        double dz = point.z - getZ();
        return Math.sqrt(dx * dx + dz * dz);
    }

    private double segmentDistance(Vec3 point) {
        Vec3 start = position();
        Vec3 dir = direction();
        Vec3 end = start.add(dir.scale(Math.max(0.5D, getLength())));
        Vec3 segment = end.subtract(start);
        double lengthSqr = segment.lengthSqr();
        if (lengthSqr < 1.0E-6D) {
            return point.distanceTo(start);
        }
        double t = Mth.clamp(point.subtract(start).dot(segment) / lengthSqr, 0.0D, 1.0D);
        return point.distanceTo(start.add(segment.scale(t)));
    }

    public Vec3 direction() {
        float yaw = getAngle() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(yaw), 0.0D, Mth.cos(yaw));
    }

    public Entity owner(ServerLevel level) {
        int id = this.getEntityData().get(DATA_OWNER);
        return id < 0 ? null : level.getEntity(id);
    }

    public float progress(float partialTick) {
        return Mth.clamp((getAge() + partialTick) / (float) Math.max(1, getMaxAge()), 0.0F, 1.0F);
    }

    public float fade() {
        int age = getAge();
        float in = Mth.clamp(age / 4.0F, 0.0F, 1.0F);
        float out = Mth.clamp((getMaxAge() - age) / 6.0F, 0.0F, 1.0F);
        return Math.min(in, out);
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
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 65536.0D;
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {

        tag.putInt("Kind", getKind());
        tag.putInt("FColor", getColor());
        tag.putFloat("Radius", getRadius());
        tag.putFloat("Length", getLength());
        tag.putFloat("Width", getWidth());
        tag.putFloat("Angle", getAngle());
        tag.putInt("Age", getAge());
        tag.putInt("MaxAge", getMaxAge());
        tag.putInt("ActiveFrom", getActiveFrom());
        tag.putInt("ActiveTo", getActiveTo());
        tag.putFloat("Damage", getDamage());
        tag.putInt("Owner", this.getEntityData().get(DATA_OWNER));
        tag.putBoolean("Locked", isLocked());
        tag.putDouble("Vx", this.velocity.x);
        tag.putDouble("Vy", this.velocity.y);
        tag.putDouble("Vz", this.velocity.z);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        setKind(tag.getInt("Kind"));
        setColor(tag.getInt("FColor"));
        setRadius(tag.getFloat("Radius"));
        setLength(tag.getFloat("Length"));
        setWidth(tag.getFloat("Width"));
        setAngle(tag.getFloat("Angle"));
        setAge(tag.getInt("Age"));
        setMaxAge(tag.getInt("MaxAge"));
        setActive(tag.getInt("ActiveFrom"), tag.getInt("ActiveTo"));
        setDamage(tag.getFloat("Damage"));
        this.getEntityData().set(DATA_OWNER, tag.getInt("Owner"));
        setLocked(tag.getBoolean("Locked"));
        this.velocity = new Vec3(tag.getDouble("Vx"), tag.getDouble("Vy"), tag.getDouble("Vz"));
    }

    public int getKind() {
        return this.getEntityData().get(DATA_KIND);
    }

    public AvatarFxEntity setKind(int kind) {
        this.getEntityData().set(DATA_KIND, kind);
        return this;
    }

    public int getColor() {
        return this.getEntityData().get(DATA_COLOR);
    }

    public AvatarFxEntity setColor(int color) {
        this.getEntityData().set(DATA_COLOR, color & 0xFFFFFF);
        return this;
    }

    public float getRadius() {
        return this.getEntityData().get(DATA_RADIUS);
    }

    public AvatarFxEntity setRadius(float radius) {
        this.getEntityData().set(DATA_RADIUS, Math.max(0.0F, radius));
        return this;
    }

    public float getLength() {
        return this.getEntityData().get(DATA_LENGTH);
    }

    public AvatarFxEntity setLength(float length) {
        this.getEntityData().set(DATA_LENGTH, Math.max(0.0F, length));
        return this;
    }

    public float getWidth() {
        return this.getEntityData().get(DATA_WIDTH);
    }

    public AvatarFxEntity setWidth(float width) {
        this.getEntityData().set(DATA_WIDTH, Math.max(0.0F, width));
        return this;
    }

    public float getAngle() {
        return this.getEntityData().get(DATA_ANGLE);
    }

    public AvatarFxEntity setAngle(float angle) {
        this.getEntityData().set(DATA_ANGLE, angle);
        return this;
    }

    public int getAge() {
        return this.getEntityData().get(DATA_AGE);
    }

    public void setAge(int age) {
        this.getEntityData().set(DATA_AGE, age);
    }

    public int getMaxAge() {
        return this.getEntityData().get(DATA_MAX_AGE);
    }

    public AvatarFxEntity setMaxAge(int maxAge) {
        this.getEntityData().set(DATA_MAX_AGE, Math.max(1, maxAge));
        return this;
    }

    public int getActiveFrom() {
        return this.getEntityData().get(DATA_ACTIVE_FROM);
    }

    public int getActiveTo() {
        return this.getEntityData().get(DATA_ACTIVE_TO);
    }

    public AvatarFxEntity setActive(int from, int to) {
        this.getEntityData().set(DATA_ACTIVE_FROM, Math.max(0, from));
        this.getEntityData().set(DATA_ACTIVE_TO, Math.max(from, to));
        return this;
    }

    public float getDamage() {
        return this.getEntityData().get(DATA_DAMAGE);
    }

    public AvatarFxEntity setDamage(float damage) {
        this.getEntityData().set(DATA_DAMAGE, Math.max(0.0F, damage));
        return this;
    }

    public AvatarFxEntity setOwnerId(int id) {
        this.getEntityData().set(DATA_OWNER, id);
        return this;
    }

    public boolean isLocked() {
        return this.getEntityData().get(DATA_LOCKED);
    }

    public AvatarFxEntity setLocked(boolean locked) {
        this.getEntityData().set(DATA_LOCKED, locked);
        return this;
    }

    public AvatarFxEntity setVelocity(Vec3 velocity) {
        this.velocity = velocity;
        return this;
    }

    public static AvatarFxEntity spawn(ServerLevel level, int kind, Vec3 position) {
        AvatarFxEntity fx = ModArenaEntities.AVATAR_FX.get().create(level);
        if (fx == null) {
            return null;
        }
        fx.moveTo(position.x, position.y, position.z, 0.0F, 0.0F);
        fx.setKind(kind);
        level.addFreshEntity(fx);
        return fx;
    }

    public static AvatarFxEntity spawnAt(ServerLevel level, int kind, double x, double y, double z) {
        return spawn(level, kind, new Vec3(x, y, z));
    }

    public static AvatarFxEntity spawnAt(ServerLevel level, int kind, BlockPos pos) {
        return spawn(level, kind, Vec3.atCenterOf(pos));
    }
}
