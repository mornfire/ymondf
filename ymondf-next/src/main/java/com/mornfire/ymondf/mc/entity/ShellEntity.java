package com.mornfire.ymondf.mc.entity;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.mc.registry.ModSounds;
import com.mornfire.ymondf.mc.registry.RegistryIds;
import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.gmld.storystate.action.StoryBridge;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

public class ShellEntity extends Monster implements GeoEntity {
    public static final String FLAG_DEFEATED = "ymondf:shell_defeated";
    public static final String FLAG_STOLEN = "ymondf:dossier_stolen";
    private static final ResourceLocation RECEIPT_CUTSCENE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "cine_receipt");
    private static final String PHANTOM_TAG = "ymondf_shell_phantom";
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("walk");
    private static final String[] PHANTOMS = {"gatekeeper", "herald", "namer", "moon", "windless"};
    private static final int WHISPER_INTERVAL = 200;
    private static final double WHISPER_RANGE = 96.0D;
    private static final float SECOND_PHASE = 0.66F;
    private static final float THIRD_PHASE = 0.33F;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final ServerBossEvent bar = new ServerBossEvent(
            Component.translatable("entity.ymondf.shell"), BossEvent.BossBarColor.RED,
            BossEvent.BossBarOverlay.PROGRESS);
    private int stage;
    private int phantomIndex;
    private int whisperTimer;
    private boolean seized;
    private boolean stolenOwnerLeft;
    private ItemStack stolen = ItemStack.EMPTY;
    private UUID stolenFrom;

    public ShellEntity(EntityType<? extends ShellEntity> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
        this.xpReward = 500;
        this.bar.setDarkenScreen(true);
        this.bar.setCreateWorldFog(false);
        this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500.0D);
        this.getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(18.0D);
        this.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.23D);
        this.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(64.0D);
        this.getAttribute(Attributes.ARMOR).setBaseValue(10.0D);
        this.setHealth(this.getMaxHealth());
    }

    public static AttributeSupplier createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 500.0D)
                .add(Attributes.ATTACK_DAMAGE, 18.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.23D)
                .add(Attributes.FOLLOW_RANGE, 64.0D)
                .add(Attributes.ARMOR, 10.0D)
                .build();
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new MeleeAttackGoal(this, 1.0D, true));
        this.targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        updateBar(level);
        updateStage(level);
        updateStolenRecovery(level);
        if (this.stage >= 1) {
            updatePhantoms(level);
        }
        whisperTimer++;
        if (this.stage <= 1 && whisperTimer >= WHISPER_INTERVAL) {
            whisperTimer = 0;
            whisper(level);
        }
    }

    private void updateBar(ServerLevel level) {
        if (isRemoved()) {
            return;
        }
        this.bar.setProgress(Math.max(0.0F, this.getHealth() / this.getMaxHealth()));
        if (this.tickCount % 10 != 0) {
            return;
        }
        for (ServerPlayer player : level.getPlayers(candidate -> !candidate.isSpectator()
                && candidate.distanceToSqr(this) <= WHISPER_RANGE * WHISPER_RANGE)) {
            if (!this.bar.getPlayers().contains(player)) {
                this.bar.addPlayer(player);
            }
        }
        for (ServerPlayer player : java.util.List.copyOf(this.bar.getPlayers())) {
            if (player.level() != level || player.distanceToSqr(this) > WHISPER_RANGE * WHISPER_RANGE) {
                this.bar.removePlayer(player);
            }
        }
    }

    private void updateStage(ServerLevel level) {
        float ratio = this.getHealth() / this.getMaxHealth();
        if (this.stage == 0 && ratio <= SECOND_PHASE) {
            this.stage = 1;
            this.level().playSound(null, blockPosition(), SoundEvents.WITHER_SPAWN,
                    SoundSource.HOSTILE, 1.0F, 0.5F);
            say(level, Component.translatable("ymondf.shell.phase2"));
        }
        if (this.stage <= 1 && ratio <= THIRD_PHASE && !this.seized) {
            this.stage = 2;
            seize(level);
        }
    }

    private void updatePhantoms(ServerLevel level) {
        if (this.phantomIndex >= PHANTOMS.length) {
            return;
        }
        boolean alive = !level.getEntitiesOfClass(EliteEntity.class,
                this.getBoundingBox().inflate(96.0D)).stream()
                .filter(phantom -> phantom.getTags().contains(PHANTOM_TAG))
                .toList().isEmpty();
        if (alive || this.tickCount % 20 != 0) {
            return;
        }
        EliteEntity phantom = switch (PHANTOMS[this.phantomIndex]) {
            case "gatekeeper" -> new EliteEntity(ModEliteEntities.GATEKEEPER.get(), level, EliteEntity.Variant.GATEKEEPER);
            case "herald" -> new EliteEntity(ModEliteEntities.HERALD.get(), level, EliteEntity.Variant.HERALD);
            case "namer" -> new EliteEntity(ModEliteEntities.NAMER.get(), level, EliteEntity.Variant.NAMER);
            case "moon" -> new EliteEntity(ModEliteEntities.GATEKEEPER.get(), level, EliteEntity.Variant.MOON_PHASE);
            default -> new EliteEntity(ModEliteEntities.HERALD.get(), level, EliteEntity.Variant.WIND_GUST);
        };
        phantom.moveTo(this.getX() + 3.0D, this.getY(), this.getZ(), this.random.nextFloat() * 360.0F, 0.0F);
        phantom.addTag(PHANTOM_TAG);
        phantom.setHealth(phantom.getMaxHealth() * 0.5F);
        level.addFreshEntity(phantom);
        this.phantomIndex++;
        this.level().playSound(null, phantom.blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    private void whisper(ServerLevel level) {
        ServerPlayer nearest = nearestPlayer(level);
        if (nearest == null) {
            return;
        }
        int day = (int) (nearest.level().getDayTime() / 24000L);
        int x = nearest.getBlockX();
        int z = nearest.getBlockZ();
        int which = 1 + this.tickCount / WHISPER_INTERVAL % 4;
        Component line = switch (which) {
            case 2 -> Component.translatable("ymondf.shell.speak.2", day);
            case 3 -> Component.translatable("ymondf.shell.speak.3", x + ", " + z);
            default -> Component.translatable("ymondf.shell.speak." + which);
        };
        nearest.sendSystemMessage(line);
        level.sendParticles(ParticleTypes.SQUID_INK, nearest.getX(), nearest.getEyeY() + 1.0D,
                nearest.getZ(), 12, 1.5D, 0.5D, 1.5D, 0.01D);
    }

    private void say(ServerLevel level, Component line) {
        for (ServerPlayer player : level.getPlayers(candidate ->
                candidate.distanceToSqr(this) <= WHISPER_RANGE * WHISPER_RANGE)) {
            player.sendSystemMessage(line);
        }
    }

    private void seize(ServerLevel level) {
        ServerPlayer target = nearestPlayer(level);
        if (target == null) {
            return;
        }
        int slot = findDossier(target);
        if (slot < 0) {
            say(level, Component.translatable("ymondf.shell.empty"));
            return;
        }
        this.stolen = target.getInventory().getItem(slot).copy();
        this.stolenFrom = target.getUUID();
        this.stolenOwnerLeft = false;
        target.getInventory().setItem(slot, ItemStack.EMPTY);
        target.inventoryMenu.broadcastChanges();
        this.seized = true;
        StoryProgress.of(target).setFlag(FLAG_STOLEN);
        say(level, Component.translatable("ymondf.shell.seize"));
        level.playSound(null, this.blockPosition(), SoundEvents.BOOK_PAGE_TURN,
                SoundSource.HOSTILE, 1.0F, 0.5F);
    }

    private void updateStolenRecovery(ServerLevel level) {
        if (this.stolen.isEmpty() || this.stolenFrom == null) {
            return;
        }
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(this.stolenFrom);
        if (owner == null) {
            this.stolenOwnerLeft = true;
            return;
        }
        if (owner.level() != level || owner.distanceToSqr(this) > 24.0D * 24.0D) {
            this.stolenOwnerLeft = true;
            return;
        }
        if (this.stolenOwnerLeft && owner.isAlive() && owner.distanceToSqr(this) <= 4.5D * 4.5D) {
            returnStolenTo(owner);
        }
    }

    private void returnStolenTo(ServerPlayer receiver) {
        if (this.stolen.isEmpty() || receiver == null) {
            return;
        }
        if (!receiver.getInventory().add(this.stolen)) {
            receiver.drop(this.stolen, false);
        }
        receiver.inventoryMenu.broadcastChanges();
        StoryProgress.of(receiver).setFlag(FLAG_STOLEN, false);
        receiver.playNotifySound(ModSounds.event("receipt.return"), SoundSource.PLAYERS, 1.0F, 1.0F);
        this.stolen = ItemStack.EMPTY;
        this.stolenOwnerLeft = false;
    }

    private static int findDossier(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(ModItems.DOSSIER.get())) {
                return slot;
            }
        }
        return -1;
    }

    private ServerPlayer nearestPlayer(ServerLevel level) {
        return level.getServer().getPlayerList().getPlayers().stream()
                .filter(candidate -> candidate.level() == level)
                .filter(candidate -> candidate.distanceToSqr(this) <= WHISPER_RANGE * WHISPER_RANGE)
                .min((left, right) -> Double.compare(left.distanceToSqr(this), right.distanceToSqr(this)))
                .orElse(null);
    }

    @Override
    public void die(DamageSource source) {
        ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
        if (this.level() instanceof ServerLevel level) {
            if (!this.stolen.isEmpty()) {
                ServerPlayer owner = this.stolenFrom == null ? null
                        : level.getServer().getPlayerList().getPlayer(this.stolenFrom);
                ServerPlayer receiver = owner == null ? killer : owner;
                returnStolenTo(receiver);
            }
            if (killer != null) {
                StoryProgress.of(killer).setFlag(FLAG_DEFEATED);
                StoryBridge.playCutscene(killer, RECEIPT_CUTSCENE);
            }
        }
        if (this.level() instanceof ServerLevel level) {
            this.spawnAtLocation(new ItemStack(ModItems.RECEIPT_PAGE.get()));
        }
        this.bar.removeAllPlayers();
        super.die(source);
    }

    @Override
    public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
        this.bar.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public void onRemovedFromLevel() {
        this.bar.removeAllPlayers();
        super.onRemovedFromLevel();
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
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Stage", this.stage);
        tag.putInt("Phantom", this.phantomIndex);
        tag.putBoolean("Seized", this.seized);
        tag.putBoolean("StolenOwnerLeft", this.stolenOwnerLeft);
        if (this.stolenFrom != null) {
            tag.putUUID("StolenFrom", this.stolenFrom);
        }
        ItemStack.OPTIONAL_CODEC.encodeStart(NbtOps.INSTANCE, this.stolen)
                .result().ifPresent(encoded -> tag.put("Stolen", encoded));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.stage = tag.getInt("Stage");
        this.phantomIndex = tag.getInt("Phantom");
        this.seized = tag.getBoolean("Seized");
        this.stolenOwnerLeft = tag.getBoolean("StolenOwnerLeft");
        if (tag.hasUUID("StolenFrom")) {
            this.stolenFrom = tag.getUUID("StolenFrom");
        }
        if (tag.contains("Stolen")) {
            this.stolen = ItemStack.OPTIONAL_CODEC.parse(NbtOps.INSTANCE, tag.get("Stolen"))
                    .result().orElse(ItemStack.EMPTY);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 5,
                state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
