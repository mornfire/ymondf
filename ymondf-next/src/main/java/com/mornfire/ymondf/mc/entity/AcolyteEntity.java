package com.mornfire.ymondf.mc.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 三助祭（设计 12）：启 / 录 / 封。幕间演出用的非敌对角色，资源 ID 与声源 ID 一致。
 */
public class AcolyteEntity extends PathfinderMob implements GeoEntity {

    public enum Variant {
        QI("acolyte_qi"),
        LU("acolyte_lu"),
        FENG("acolyte_feng");

        private final String id;

        Variant(String id) {
            this.id = id;
        }

        public String id() {
            return this.id;
        }
    }

    private static final EntityDataAccessor<String> DATA_VARIANT =
            SynchedEntityData.defineId(AcolyteEntity.class, EntityDataSerializers.STRING);

    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation TALK = RawAnimation.begin().thenLoop("talk");

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

    public AcolyteEntity(EntityType<? extends AcolyteEntity> type, Level level) {
        this(type, level, Variant.QI);
    }

    public AcolyteEntity(EntityType<? extends AcolyteEntity> type, Level level, Variant variant) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 0;
        this.setVariant(variant);
    }

    public static AttributeSupplier createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.2D)
                .add(Attributes.FOLLOW_RANGE, 16.0D)
                .build();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_VARIANT, Variant.QI.id());
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(4, new RandomLookAroundGoal(this));
    }

    public Variant getVariant() {
        for (Variant variant : Variant.values()) {
            if (variant.id().equals(this.entityData.get(DATA_VARIANT))) {
                return variant;
            }
        }
        return Variant.QI;
    }

    public void setVariant(Variant variant) {
        this.entityData.set(DATA_VARIANT, variant.id());
    }

    @Override
    public EntityDimensions getDefaultDimensions(Pose pose) {
        return EntityDimensions.scalable(0.6F, 2.4F).withEyeHeight(2.2F);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            Player near = this.level().getNearestPlayer(this, 6.0D);
            return state.setAndContinue(near == null ? IDLE : TALK);
        }));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
