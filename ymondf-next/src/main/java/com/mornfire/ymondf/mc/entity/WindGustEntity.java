package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.combat.WindElementScanner;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WindGustEntity extends Mob {
    public static final double MAX_HEALTH = 100.0D;
    public static final double ATTACK_DAMAGE = 6.0D;
    private static final float BASE_HIT_DAMAGE = 3.0F;
    private static final float SELF_DAMAGE = 20.0F;
    private static final double SPEED = 0.75D;

    private static final double HIT_INFLATE = 0.8D;
    private static final int CHARGE_INTERVAL = 24;
    private static final int LIFETIME = 20 * 20;

    private int cooldown = 20;
    private int age;
    private float carriedBonus;
    private int color = 0xE8F0FF;

    public WindGustEntity(EntityType<? extends WindGustEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, MAX_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, ATTACK_DAMAGE)
                .add(Attributes.MOVEMENT_SPEED, 0.0D);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (++this.age > LIFETIME || this.getHealth() <= 0.0F) {
            this.discard();
            return;
        }
        WindElementScanner.Scan scan = WindElementScanner.scan(level, this.position());
        this.color = scan.color();
        this.carriedBonus = Math.max(this.carriedBonus, scan.bonus());
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, this.getX(), this.getY() + 1.0D,
                this.getZ(), 2, 0.4D, 0.7D, 0.4D, 0.005D);
        if (this.cooldown > 0) {
            this.cooldown--;
            return;
        }
        Player nearest = level.getNearestPlayer(this, 48.0D);
        ServerPlayer target = nearest instanceof ServerPlayer server && !server.isSpectator()
                ? server : null;
        if (target == null) {
            this.discard();
            return;
        }

        Vec3 aim = target.getBoundingBox().getCenter();
        Vec3 dir = aim.subtract(this.position());
        if (dir.lengthSqr() < 0.01D) {
            dir = new Vec3(1.0D, 0.0D, 0.0D);
        }
        this.setPos(this.position().add(dir.normalize().scale(SPEED)));
        if (target.getBoundingBox().inflate(HIT_INFLATE).contains(this.position())) {
            target.hurt(level.damageSources().indirectMagic(this, null),
                    BASE_HIT_DAMAGE + this.carriedBonus);
            level.playSound(null, target.blockPosition(), SoundEvents.ELYTRA_FLYING,
                    SoundSource.HOSTILE, 1.4F, 0.9F);
            this.setHealth(Math.max(0.0F, this.getHealth() - SELF_DAMAGE));
            this.carriedBonus = 0.0F;
            this.cooldown = CHARGE_INTERVAL;
            if (this.getHealth() <= 0.0F) {
                level.sendParticles(ParticleTypes.POOF, this.getX(), this.getY() + 1.0D,
                        this.getZ(), 30, 1.0D, 1.2D, 1.0D, 0.06D);
                this.discard();
            }
        }
    }

    public int elementColor() {
        return this.color;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    protected void registerGoals() {
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("GustAge", this.age);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.age = tag.getInt("GustAge");
    }
}
