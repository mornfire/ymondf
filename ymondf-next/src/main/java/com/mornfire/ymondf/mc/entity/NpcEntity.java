package com.mornfire.ymondf.mc.entity;

import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.ymondf.core.ModId;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class NpcEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> DATA_NPC_ID =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Boolean> DATA_WRITING =
            SynchedEntityData.defineId(NpcEntity.class, EntityDataSerializers.BOOLEAN);
    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);
    private static final int RUSTLE_MIN = 600;
    private static final int RUSTLE_MAX = 1200;

    private int rustleTimer = RUSTLE_MIN;

    public NpcEntity(EntityType<? extends NpcEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        this.xpReward = 0;
    }

    @Override
    protected void registerGoals() {

    }

    @Override
    public void tick() {
        super.tick();
        if (isWriting()) {
            this.yHeadRot = this.getYRot();
            this.yHeadRotO = this.getYRot();
        }
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (this.level().isClientSide() || this.tickCount % 10 != 0) {
            return;
        }
        if (isWriting()) {
            this.rustleTimer -= 10;
            if (this.rustleTimer <= 0) {
                this.rustleTimer = RUSTLE_MIN + this.random.nextInt(RUSTLE_MAX - RUSTLE_MIN);
                if (this.level().getNearestPlayer(this, 16.0D) != null) {
                    this.playSound(SoundEvents.BOOK_PAGE_TURN, 0.22F,
                            0.75F + this.random.nextFloat() * 0.2F);
                }
            }
        }
        Player nearby = this.level().getNearestPlayer(this, 8.0D);
        boolean looksUp = nearby != null && !nearby.isSpectator() && nearby.isAlive();
        if (looksUp && isWriting()) {
            this.playSound(SoundEvents.BOOK_PAGE_TURN, 0.7F, 1.0F);
        }
        setWriting(!looksUp);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_NPC_ID, "");
        builder.define(DATA_WRITING, true);
    }

    public String npcId() {
        return this.entityData.get(DATA_NPC_ID);
    }

    public void setNpcId(String id) {
        this.entityData.set(DATA_NPC_ID, id);
        refreshName();
    }

    private void refreshName() {
        if (npcId().isEmpty()) {
            return;
        }
        String shortId = npcId().substring(npcId().lastIndexOf('_') + 1);
        setCustomName(Component.translatable("ymondf.npc." + shortId + ".name"));
        setCustomNameVisible(true);
    }

    public boolean isWriting() {
        return this.entityData.get(DATA_WRITING);
    }

    public void setWriting(boolean writing) {
        this.entityData.set(DATA_WRITING, writing);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("NpcId", npcId());
        tag.putBoolean("Writing", isWriting());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNpcId(tag.getString("NpcId"));
        setWriting(tag.getBoolean("Writing"));
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (npcId().isEmpty()) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            if (Dialogues.isTalking(serverPlayer)) {
                return InteractionResult.CONSUME;
            }
            if (!Dialogues.start(serverPlayer, dialogueId())) {
                LOG.warn("[ymondf] npc dialogue not found: {}", dialogueId());
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.sidedSuccess(true);
    }

    private ResourceLocation dialogueId() {
        return ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, npcId());
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected boolean canRide(@Nullable net.minecraft.world.entity.Entity vehicle) {
        return false;
    }
}
