package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.mc.archive.CredentialParts;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 三座核对点的精英实体（设计 09：「守门者 / 报信者 / 命名者，每个精英掉一件密钥部件」）。
 *
 * <p>三者共用一套普通近战行为，差异只体现在变体上：外观、血量与掉落由 {@link Variant} 决定。
 * 设计文档里的特殊机制（守门者的屏障、报信者的镜像、命名者的点名）留在后续批次按场次补，
 * 当前版本先保证它们能被召唤、能在实机里正常战斗并稳定掉出部件。</p>
 */
public class EliteEntity extends Monster implements GeoEntity {

    public enum Variant {
        GATEKEEPER("gatekeeper", 1, 120.0F, 7.0F),
        HERALD("herald", 2, 90.0F, 6.0F),
        NAMER("namer", 3, 110.0F, 8.0F),
        NAMER_SECOND("namer_second", -1, 150.0F, 8.0F),
        MOON_PHASE("moon", -1, 80.0F, 5.0F),
        WIND_GUST("windless", -1, 80.0F, 5.0F);

        private final String id;
        private final int partIndex;
        private final float health;
        private final float attack;

        Variant(String id, int partIndex, float health, float attack) {
            this.id = id;
            this.partIndex = partIndex;
            this.health = health;
            this.attack = attack;
        }

        public String id() {
            return this.id;
        }

        public int partIndex() {
            return this.partIndex;
        }

        public float health() {
            return this.health;
        }

        public float attack() {
            return this.attack;
        }
    }

    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(EliteEntity.class, EntityDataSerializers.STRING);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public EliteEntity(EntityType<? extends EliteEntity> type, Level level) {
        this(type, level, Variant.GATEKEEPER);
    }

    public EliteEntity(EntityType<? extends EliteEntity> type, Level level, Variant variant) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 30;
        this.setVariant(variant);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(variant.health());
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(variant.attack());
        this.setHealth(variant.health());
    }

    public static AttributeSupplier createAttributes(Variant variant) {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, variant.health())
                .add(Attributes.MOVEMENT_SPEED, 0.26D)
                .add(Attributes.ATTACK_DAMAGE, variant.attack())
                .add(Attributes.FOLLOW_RANGE, 32.0D)
                .add(Attributes.ARMOR, 4.0D)
                .build();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, Variant.GATEKEEPER.id());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0D, true));
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this));
        this.targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public Variant getVariant() {
        for (Variant variant : Variant.values()) {
            if (variant.id().equals(this.entityData.get(DATA_VARIANT))) {
                return variant;
            }
        }
        return Variant.GATEKEEPER;
    }

    public void setVariant(Variant variant) {
        this.entityData.set(DATA_VARIANT, variant.id());
    }

    @Override
    public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(
            net.minecraft.world.entity.Pose pose) {
        return net.minecraft.world.entity.EntityDimensions.scalable(0.8F, 2.2F)
                .withEyeHeight(1.9F);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(this.level() instanceof net.minecraft.server.level.ServerLevel level)) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayers().stream()
                .filter(candidate -> candidate.level() == level)
                .filter(candidate -> candidate.distanceToSqr(this) <= 64.0D * 64.0D)
                .min((a, b) -> Double.compare(a.distanceToSqr(this), b.distanceToSqr(this)))
                .orElse(null);
        if (player == null) {
            return;
        }
        int part = getVariant().partIndex();
        if (part < 0) {
            return;
        }
        if (!CredentialParts.present(player)[part]) {
            CredentialParts.grant(player, part);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof LivingEntity living) {
            this.setLastHurtByMob(living);
        }
        return hurt;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4,
                state -> state.setAndContinue(state.isMoving() && getVariant() != Variant.NAMER_SECOND
                        ? WALK : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
