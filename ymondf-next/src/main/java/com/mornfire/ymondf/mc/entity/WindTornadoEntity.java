package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.combat.WindElementScanner;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WindTornadoEntity extends Entity {

    public static final int LIFETIME_TICKS = 20 * 12;

    private static final int[] HIT_DAMAGE = {3, 3, 3, 2, 2, 2, 2};
    private static final double SPEED = 0.85D;

    private static final double HIT_INFLATE = 0.8D;
    private static final int PAUSE_TICKS = 8;
    private static final double RETREAT_DISTANCE = 7.0D;

    private int hitIndex;
    private int pause;
    private int age;
    private float carriedBonus;
    private int color = 0xE8F0FF;

    public WindTornadoEntity(EntityType<? extends WindTornadoEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.noCulling = false;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (++this.age > LIFETIME_TICKS) {
            this.discard();
            return;
        }
        WindElementScanner.Scan scan = WindElementScanner.scan(level, this.position());
        this.carriedBonus = scan.bonus();
        this.color = scan.color();
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, this.getX(), this.getY() + 0.6D,
                this.getZ(), 2, 0.5D, 0.5D, 0.5D, 0.01D);
        level.sendParticles(ParticleTypes.CLOUD, this.getX(), this.getY() + 0.8D,
                this.getZ(), 6, 0.6D, 0.8D, 0.6D, 0.02D);
        if (this.pause > 0) {
            this.pause--;
            return;
        }
        if (this.hitIndex >= HIT_DAMAGE.length) {
            this.discard();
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
        if (dir.lengthSqr() < 1.0E-4D) {
            dir = new Vec3(1.0D, 0.0D, 0.0D);
        }
        this.setPos(this.position().add(dir.normalize().scale(SPEED)));
        if (target.getBoundingBox().inflate(HIT_INFLATE).contains(this.position())) {
            float damage = HIT_DAMAGE[this.hitIndex] + this.carriedBonus;
            target.hurt(level.damageSources().indirectMagic(this, null), damage);
            level.playSound(null, target.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP,
                    SoundSource.HOSTILE, 1.2F, 1.1F);
            level.sendParticles(ParticleTypes.CLOUD, target.getX(), target.getY() + 1.0D,
                    target.getZ(), 20, 0.8D, 0.8D, 0.8D, 0.12D);
            this.hitIndex++;
            this.pause = PAUSE_TICKS;
            Vec3 away = this.position().subtract(aim);
            if (away.lengthSqr() < 1.0E-4D) {
                away = new Vec3(1.0D, 0.0D, 0.0D);
            }
            this.setPos(aim.add(away.normalize().scale(RETREAT_DISTANCE)));
        }
    }

    public int elementColor() {
        return this.color;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.hitIndex = tag.getInt("HitIndex");
        this.age = tag.getInt("Age");
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putInt("HitIndex", this.hitIndex);
        tag.putInt("Age", this.age);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }
}
