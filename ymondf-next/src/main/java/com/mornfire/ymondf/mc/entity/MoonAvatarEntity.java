package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.combat.AvatarBar;
import com.mornfire.ymondf.mc.combat.AvatarSkills;
import com.mornfire.ymondf.mc.combat.MoonAvatarDeathSequence;
import com.mornfire.ymondf.mc.combat.MoonAvatarDuel;
import com.mornfire.ymondf.mc.world.ArenaMutationData;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class MoonAvatarEntity extends Monster implements GeoEntity {

    public static final int PHASE_COUNT = MoonAvatarDuel.PHASE_COUNT;
    public static final float PHASE_HEALTH = MoonAvatarDuel.PHASE_HEALTH;

    public static final int ANIM_NONE = 0;
    public static final int ANIM_FALL = 1;
    public static final int ANIM_LAND = 2;
    public static final int ANIM_DOWN = 3;
    public static final int ANIM_RISE = 4;
    public static final int ANIM_DEATH = 5;

    private static final int DEATH_END_AGE = MoonAvatarDeathSequence.DEATH_END_AGE;

    private static final int DEATH_RESUME_AGE = 118;
    private static final int DEATH_FADE_START = 70;
    private static final int DEATH_FADE_LENGTH = 50;

    private static final float MAX_TURN_PER_TICK = 12.0F;
    private static final int LOCOMOTION_HYSTERESIS = 6;
    private static final double WALK_SPEED_SQR = 0.0045D;

    private static final double BOSS_BAR_RANGE = 96.0D;

    private static final int BAR_SYNC_INTERVAL = 10;

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final RawAnimation CAST = RawAnimation.begin().thenLoop("cast");
    private static final RawAnimation FALL = RawAnimation.begin().thenPlay("fall");
    private static final RawAnimation LAND = RawAnimation.begin().thenPlay("land");
    private static final RawAnimation DOWN = RawAnimation.begin().thenPlay("down");
    private static final RawAnimation RISE = RawAnimation.begin().thenPlay("rise");
    private static final RawAnimation DEATH = RawAnimation.begin().thenPlay("death");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CAST =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CLONE =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> DATA_ALPHA =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_HALO =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> DATA_DORMANT =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Float> DATA_LIE =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.FLOAT);

    private static final EntityDataAccessor<Float> DATA_FALL =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> DATA_ANIM =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_FLASH =
            SynchedEntityData.defineId(MoonAvatarEntity.class, EntityDataSerializers.INT);

    private boolean deathTriggered;
    private int breakTicks;

    private int locomotion;
    private int locomotionTicks;
    private int deathAge;
    private int stopTicks;

    private int phaseTicks;
    private boolean ultUsed;
    private int ultPhase = -1;
    private int ultTicks;

    private final AvatarSkills.State skills = new AvatarSkills.State();
    private final AvatarBar bar = new AvatarBar();

    public MoonAvatarEntity(EntityType<? extends MoonAvatarEntity> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
        this.setPersistenceRequired();
        this.xpReward = 150;
        this.setCustomName(Component.translatable("entity.ymondf.moon_avatar"));
    }

    public static AttributeSupplier createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, PHASE_HEALTH)
                .add(Attributes.MOVEMENT_SPEED, 0.22D)
                .add(Attributes.ATTACK_DAMAGE, 9.0D)
                .add(Attributes.ARMOR, 15.0D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .build();
    }

    @Override
    protected void registerGoals() {
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {

        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, 0);
        builder.define(DATA_CAST, 0);
        builder.define(DATA_CLONE, false);
        builder.define(DATA_ALPHA, 1.0F);
        builder.define(DATA_HALO, 1.0F);
        builder.define(DATA_DORMANT, false);
        builder.define(DATA_LIE, 0.0F);
        builder.define(DATA_FALL, 1.0F);
        builder.define(DATA_ANIM, ANIM_NONE);
        builder.define(DATA_FLASH, 0);
    }

    public int getPhase() {
        return Mth.clamp(this.getEntityData().get(DATA_PHASE), 0, PHASE_COUNT - 1);
    }

    public boolean isClone() {
        return this.getEntityData().get(DATA_CLONE);
    }

    public boolean isCasting() {
        return this.getEntityData().get(DATA_CAST) > 0;
    }

    public void setCast(int ticks) {
        this.getEntityData().set(DATA_CAST, Math.max(0, ticks));
    }

    public AvatarSkills.State skillState() {
        return this.skills;
    }

    public float getAlpha() {
        return this.getEntityData().get(DATA_ALPHA);
    }

    public void setAlpha(float alpha) {
        this.getEntityData().set(DATA_ALPHA, Mth.clamp(alpha, 0.0F, 1.0F));
    }

    public float getHalo() {
        return this.getEntityData().get(DATA_HALO);
    }

    public void setHalo(float value) {
        this.getEntityData().set(DATA_HALO, Mth.clamp(value, 0.0F, 1.0F));
    }

    public boolean isDormant() {
        return this.getEntityData().get(DATA_DORMANT);
    }

    public void setDormant(boolean dormant) {
        this.getEntityData().set(DATA_DORMANT, dormant);
        if (dormant) {
            this.setTarget(null);
        }
    }

    public float getLie() {
        return this.getEntityData().get(DATA_LIE);
    }

    public void setLie(float lie) {
        this.getEntityData().set(DATA_LIE, Mth.clamp(lie, 0.0F, 1.0F));
    }

    public float getFall() {
        return this.getEntityData().get(DATA_FALL);
    }

    public void setFall(float progress) {
        this.getEntityData().set(DATA_FALL, Mth.clamp(progress, 0.0F, 1.0F));
    }

    public boolean isDeathTriggered() {
        return this.deathTriggered;
    }

    public int getAnim() {
        return this.getEntityData().get(DATA_ANIM);
    }

    public void setAnim(int anim) {
        this.getEntityData().set(DATA_ANIM, Mth.clamp(anim, ANIM_NONE, ANIM_DEATH));
    }

    public int getFlash() {
        return this.getEntityData().get(DATA_FLASH);
    }

    public void setFlash(int ticks) {
        this.getEntityData().set(DATA_FLASH, Math.max(0, ticks));
    }

    @Override
    public void tick() {
        super.tick();
        updateLocomotion();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        tickBar();
        if (getFlash() > 0) {
            setFlash(getFlash() - 1);
        }
        if (this.deathTriggered) {
            tickDying();
            return;
        }
        if (isClone()) {
            return;
        }
        if (this.stopTicks > 0) {
            this.stopTicks--;
            return;
        }
        if (isCasting()) {
            setCast(getEntityData().get(DATA_CAST) - 1);
        }

        if (this.ultPhase >= 0) {
            if (--this.ultTicks <= 0) {
                resolveUltimate(level);
            }
            return;
        }
        if (isDormant()) {
            return;
        }
        this.phaseTicks++;
        if (MoonAvatarDuel.shouldStartUltimate(getPhase(), getHealth(), getMaxHealth(),
                this.phaseTicks, this.ultUsed)) {
            startUltimate(level);
            return;
        }
        if (this.breakTicks > 0) {

            this.breakTicks--;
            return;
        }
        hoverTowardTarget();
        AvatarSkills.tick(this, level);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (isClone() || this.breakTicks > 0 || isDormant() || this.deathTriggered) {
            return false;
        }

        if (source.getDirectEntity() instanceof Player player
                && player.getMainHandItem().isEmpty()
                && MoonAvatarDuel.isUnarmedHit(true, player.getAttackStrengthScale(0.5F))) {
            return unarmedHit(source);
        }
        MoonAvatarDuel.Hit hit = MoonAvatarDuel.applyDamage(getPhase(), getHealth(), amount);
        if (!hit.applied()) {
            return false;
        }
        if (hit.phaseAdvanced()) {
            advancePhase();
            return true;
        }
        boolean damaged = super.hurt(source, amount);
        if (damaged) {
            setFlash(3);

            if (amount >= 20.0F) {
                this.stopTicks = 2;
            }
        }
        return damaged;
    }

    private boolean unarmedHit(DamageSource source) {
        MoonAvatarDuel.Hit hit = MoonAvatarDuel.applyUnarmed(getPhase(), getHealth());
        if (!hit.applied()) {
            return false;
        }
        if (hit.phaseAdvanced()) {
            advancePhase();
            return true;
        }
        setHealth(hit.remainingHealth());
        setFlash(3);
        if (this.level() instanceof ServerLevel level) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_HURT,
                    SoundSource.NEUTRAL, 0.6F, 1.2F);
        }
        if (hit.remainingHealth() <= 0.0F) {
            die(source);
        }
        return true;
    }

    private void advancePhase() {
        this.getEntityData().set(DATA_PHASE, MoonAvatarDuel.nextPhase(getPhase()));
        this.setHealth(MoonAvatarDuel.PHASE_HEALTH);
        this.breakTicks = MoonAvatarDuel.BREAK_TICKS;
        this.phaseTicks = 0;
        this.ultUsed = false;
        AvatarSkills.reset(this);
        phaseBurst();
        if (this.level() instanceof ServerLevel level) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK,
                    SoundSource.NEUTRAL, 2.5F, 0.55F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.ANVIL_LAND,
                    SoundSource.NEUTRAL, 2.0F, 0.5F);
        }
    }

    private void phaseBurst() {
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        Vec3 at = position().add(0.0D, 1.6D, 0.0D);
        AvatarFxEntity nova = AvatarFxEntity.spawn(level, AvatarFxEntity.NOVA, at);
        if (nova != null) {
            nova.setRadius(6.0F).setColor(0xC9A7FF).setMaxAge(30);
        }
        for (ServerPlayer player : level.players()) {
            player.playNotifySound(SoundEvents.BEACON_ACTIVATE, SoundSource.NEUTRAL, 1.6F, 0.6F);
        }
    }

    private void startUltimate(ServerLevel level) {
        int leadTicks = AvatarSkills.ultimateLeadTicks();
        this.ultUsed = true;
        this.ultPhase = getPhase();
        this.ultTicks = leadTicks;
        this.setDormant(true);
        this.setCast(1);
        AvatarSkills.clearArenaMobs(level);
        for (ServerPlayer player : level.players()) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE,
                    leadTicks + 20, 4, false, false));
        }
    }

    private void resolveUltimate(ServerLevel level) {
        if (this.ultPhase < 0) {
            return;
        }
        int phase = this.ultPhase;
        this.ultPhase = -1;
        this.ultTicks = 0;
        AvatarSkills.applyUltimateImpact(this, level, phase);
        this.setDormant(false);
        this.phaseTicks = 0;
        AvatarSkills.reset(this);
    }

    public boolean isUltimateActive() {
        return this.ultPhase >= 0;
    }

    private void tickDying() {
        this.deathAge++;
        if (this.deathAge > DEATH_FADE_START) {
            setAlpha(Mth.clamp(
                    1.0F - (this.deathAge - DEATH_FADE_START) / (float) DEATH_FADE_LENGTH,
                    0.0F, 1.0F));
        }
        if (this.deathAge >= DEATH_END_AGE) {
            if (this.level() instanceof ServerLevel level) {
                MoonAvatarDeathSequence.finish(level);
            }
            discard();
        }
    }

    private void tickBar() {
        if (isClone() || this.deathTriggered || (isDormant() && !isUltimateActive())) {
            this.bar.dispose();
            return;
        }
        this.bar.update(AvatarBar.progress(getPhase(), getHealth(), getMaxHealth(), PHASE_COUNT),
                AvatarBar.color(getPhase()));
        if (this.tickCount % BAR_SYNC_INTERVAL == 0) {
            this.bar.sync(nearbyBarPlayers());
        }
    }

    private List<ServerPlayer> nearbyBarPlayers() {
        return this.level().getEntitiesOfClass(ServerPlayer.class,
                this.getBoundingBox().inflate(BOSS_BAR_RANGE), player -> !player.isSpectator());
    }

    @Override
    public void remove(RemovalReason reason) {
        this.bar.dispose();
        super.remove(reason);
    }

    private void hoverTowardTarget() {
        LivingEntity target = getTarget();
        if (target == null) {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.8D));
            return;
        }
        Vec3 to = target.position().add(0.0D, 1.8D, 0.0D).subtract(position());
        double horizontal = Math.sqrt(to.x * to.x + to.z * to.z);
        if (horizontal > 4.5D) {
            Vec3 push = new Vec3(to.x, 0.0D, to.z).normalize().scale(0.075D);
            this.setDeltaMovement(this.getDeltaMovement().scale(0.9D).add(push));
        } else {
            this.setDeltaMovement(this.getDeltaMovement().scale(0.82D));
        }
        if (horizontal > 0.15D) {
            float targetYaw = (float) Math.toDegrees(Math.atan2(to.z, to.x)) - 90.0F;
            float delta = Mth.wrapDegrees(targetYaw - this.getYRot());
            float step = Mth.clamp(delta, -MAX_TURN_PER_TICK, MAX_TURN_PER_TICK);
            this.setYRot(this.getYRot() + step);
            this.yBodyRot = this.getYRot();
            this.yHeadRot = this.getYRot();
        }
        getLookControl().setLookAt(target, MAX_TURN_PER_TICK, MAX_TURN_PER_TICK);
    }

    private void updateLocomotion() {
        int desired = this.getDeltaMovement().horizontalDistanceSqr() > WALK_SPEED_SQR ? 1 : 0;
        if (desired == this.locomotion) {
            this.locomotionTicks = 0;
            return;
        }
        if (++this.locomotionTicks >= LOCOMOTION_HYSTERESIS) {
            this.locomotion = desired;
            this.locomotionTicks = 0;
        }
    }

    @Override
    public void die(DamageSource source) {
        if (this.deathTriggered) {
            return;
        }
        this.deathTriggered = true;
        this.deathAge = 0;
        this.setDormant(true);
        this.setCast(0);
        this.setAnim(ANIM_DEATH);
        super.die(source);
        if (this.level() instanceof ServerLevel level) {

            ArenaMutationData.restoreAll(level);
            deathFx(level);

            MoonAvatarDeathSequence.begin(this, level);
        }
    }

    private void deathFx(ServerLevel level) {
        Vec3 at = position();
        AvatarFxEntity pillar = AvatarFxEntity.spawn(level, AvatarFxEntity.PILLAR, at);
        if (pillar != null) {
            pillar.setRadius(1.5F).setColor(0xD8CCFF).setMaxAge(60);
        }
        AvatarFxEntity nova = AvatarFxEntity.spawn(level, AvatarFxEntity.NOVA, at);
        if (nova != null) {
            nova.setRadius(5.0F).setColor(0xE8E0FF).setMaxAge(30);
        }
    }

    @Override
    protected void tickDeath() {
    }

    public void forcePhase(int phase) {
        this.getEntityData().set(DATA_PHASE, Mth.clamp(phase, 0, PHASE_COUNT - 1));
        this.setHealth(PHASE_HEALTH);
        this.phaseTicks = 0;
        this.ultUsed = false;
        this.breakTicks = 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {

        controllers.add(new AnimationController<>(this, "main", 5, state -> switch (getAnim()) {
            case ANIM_DEATH -> state.setAndContinue(DEATH);
            case ANIM_FALL -> state.setAndContinue(FALL);
            case ANIM_LAND -> state.setAndContinue(LAND);
            case ANIM_DOWN -> state.setAndContinue(DOWN);
            case ANIM_RISE -> state.setAndContinue(RISE);
            default -> {
                if (isCasting()) {
                    yield state.setAndContinue(CAST);
                }
                yield state.setAndContinue(this.locomotion == 1 ? WALK : IDLE);
            }
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", getPhase());
        tag.putBoolean("Clone", isClone());
        tag.putBoolean("DeathTriggered", this.deathTriggered);
        tag.putInt("DeathAge", this.deathAge);
        tag.putInt("PhaseTicks", this.phaseTicks);
        tag.putBoolean("UltUsed", this.ultUsed);
        tag.putInt("BreakTicks", this.breakTicks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.getEntityData().set(DATA_PHASE, tag.getInt("Phase"));
        this.getEntityData().set(DATA_CLONE, tag.getBoolean("Clone"));
        this.deathTriggered = tag.getBoolean("DeathTriggered");
        this.phaseTicks = tag.getInt("PhaseTicks");
        this.ultUsed = tag.getBoolean("UltUsed");
        this.breakTicks = tag.getInt("BreakTicks");
        if (this.deathTriggered) {
            this.deathAge = tag.contains("DeathAge")
                    ? Math.max(0, tag.getInt("DeathAge"))
                    : DEATH_RESUME_AGE;
            this.setAnim(ANIM_DEATH);
            this.setDormant(true);
            this.setAlpha(Mth.clamp(
                    1.0F - (this.deathAge - DEATH_FADE_START) / (float) DEATH_FADE_LENGTH,
                    0.0F, 1.0F));
        }
    }
}
