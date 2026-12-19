package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.registry.ModItems;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class MoonCannonEntity extends Entity implements GeoEntity {
    public static final int STATE_IDLE = 0;
    public static final int STATE_LOADED = 1;
    public static final int STATE_FIRING = 2;
    public static final int STATE_COOLDOWN = 3;

    public static final int CHARGE_TICKS = 15;
    public static final int BEAM_TICKS = 10;
    public static final int COOLDOWN_TICKS = 100;

    public static final float HIT_DAMAGE = 0.01F;

    private static final double MUZZLE_FORWARD = 2.4D;
    private static final double MUZZLE_HEIGHT = 1.85D;

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(MoonCannonEntity.class, EntityDataSerializers.INT);

    private static final RawAnimation ANIM_IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation ANIM_FIRE = RawAnimation.begin().thenPlay("fire");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private int stateTimer;

    public MoonCannonEntity(EntityType<?> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, STATE_IDLE);
    }

    public int getState() {
        return this.getEntityData().get(DATA_STATE);
    }

    private void setState(int state) {
        this.getEntityData().set(DATA_STATE, state);
        this.stateTimer = 0;
    }

    public boolean isCharged() {
        int state = getState();
        return state == STATE_LOADED || state == STATE_FIRING;
    }

    public Vec3 muzzle() {

        float yaw = -this.getYRot() * Mth.DEG_TO_RAD;
        Vec3 local = new Vec3(-MUZZLE_FORWARD, 0.0D, 0.0D).yRot(yaw);
        return position().add(local.x, MUZZLE_HEIGHT, local.z);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level) || isRemoved()) {
            return;
        }
        switch (getState()) {
            case STATE_LOADED -> {
                if (this.stateTimer < CHARGE_TICKS) {
                    this.stateTimer++;
                    if (this.stateTimer % 3 == 0) {
                        chargeMuzzle(level);
                    }
                }
            }
            case STATE_FIRING -> {
                this.stateTimer++;
                if (this.stateTimer >= BEAM_TICKS) {
                    impact(level);
                    setState(STATE_COOLDOWN);
                }
            }
            case STATE_COOLDOWN -> {
                if (++this.stateTimer >= COOLDOWN_TICKS) {
                    setState(STATE_IDLE);
                }
            }
            default -> {
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (getState() == STATE_LOADED) {
            fire((ServerLevel) this.level());
            return InteractionResult.SUCCESS;
        }
        if (getState() != STATE_IDLE) {
            play(SoundEvents.STONE_BUTTON_CLICK_OFF, 0.5F, 1.0F);
            return InteractionResult.SUCCESS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(ModItems.MOON_SHARD.get())) {
            player.displayClientMessage(Component.translatable("message.ymondf.cannon.empty"), true);
            play(SoundEvents.STONE_BUTTON_CLICK_OFF, 0.4F, 0.8F);
            return InteractionResult.SUCCESS;
        }
        if (!player.getAbilities().instabuild) {
            held.shrink(1);
        }
        setState(STATE_LOADED);
        play(SoundEvents.RESPAWN_ANCHOR_CHARGE, 1.2F, 1.3F);
        if (this.level() instanceof ServerLevel level) {
            burst(level, ParticleTypes.ENCHANT, muzzle(), 26, 0.55D, 0.02D);
        }
        return InteractionResult.SUCCESS;
    }

    private void fire(ServerLevel level) {
        play(SoundEvents.FIREWORK_ROCKET_LAUNCH, 1.8F, 0.55F);
        burst(level, ParticleTypes.FLAME, muzzle(), 22, 0.28D, 0.03D);
        burst(level, ParticleTypes.END_ROD, muzzle(), 14, 0.18D, 0.06D);
        setState(STATE_FIRING);
    }

    private void chargeMuzzle(ServerLevel level) {
        double angle = this.stateTimer * 0.9D;
        Vec3 at = muzzle().add(Math.cos(angle) * 0.55D, 0.35D + Math.sin(angle) * 0.2D,
                Math.sin(angle) * 0.55D);
        burst(level, ParticleTypes.END_ROD, at, 1, 0.04D, 0.0D);
    }

    private void impact(ServerLevel level) {
        MoonEntity moon = MoonEntity.active(level);
        if (moon == null) {
            return;
        }
        moon.strike(HIT_DAMAGE);
        play(SoundEvents.GENERIC_EXPLODE.value(), 6.0F, 0.5F);
        play(SoundEvents.BELL_RESONATE, 4.0F, 0.7F);

    }

    private void play(SoundEvent sound, float volume, float pitch) {
        this.level().playSound(null, getX(), getY(), getZ(), sound,
                SoundSource.BLOCKS, volume, pitch);
    }

    private static void burst(ServerLevel level, ParticleOptions type, Vec3 at, int count,
                              double spread, double speed) {
        for (ServerPlayer player : level.players()) {
            level.sendParticles(player, type, true, at.x, at.y, at.z, count,
                    spread, spread, spread, speed);
        }
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {

        tag.putInt("CannonState", getState());
        tag.putInt("CannonTimer", this.stateTimer);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        this.getEntityData().set(DATA_STATE, tag.getInt("CannonState"));
        this.stateTimer = tag.getInt("CannonTimer");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 3, state ->
                state.setAndContinue(getState() == STATE_FIRING ? ANIM_FIRE : ANIM_IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean canBeCollidedWith() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 160.0D * 160.0D;
    }
}
