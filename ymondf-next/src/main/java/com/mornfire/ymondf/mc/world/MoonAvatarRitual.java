package com.mornfire.ymondf.mc.world;

import com.mornfire.gmld.cutscene.Cutscenes;
import com.mornfire.gmld.cutscene.event.CutsceneFinishedEvent;
import com.mornfire.gmld.cutscene.event.CutsceneTickEvent;
import com.mornfire.gmld.dialogue.Dialogues;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.core.TickScheduler;
import com.mornfire.ymondf.mc.YmondfMod;
import com.mornfire.ymondf.mc.combat.MoonDefeatedEvent;
import com.mornfire.ymondf.mc.config.YmondfConfig;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import com.mornfire.ymondf.mc.entity.MoonEntity;
import com.mornfire.ymondf.mc.entity.ModArenaEntities;
import com.mornfire.ymondf.mc.net.FadePayload;
import com.mornfire.ymondf.mc.net.ShakePayload;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class MoonAvatarRitual {
    private static final ResourceLocation CUTSCENE = ResourceLocation.fromNamespaceAndPath(
            ModId.MOD_ID, "avatar_descent");
    private static final ResourceLocation OLD_CUTSCENE = ResourceLocation.fromNamespaceAndPath(
            "gmld", "avatar_descent");
    private static final ResourceLocation DIALOGUE = ResourceLocation.fromNamespaceAndPath(
            ModId.MOD_ID, "avatar_descent");

    private static final int TOTAL_TICKS = 600;
    private static final int FALL_START = 80;
    private static final int APPEAR_END = 200;
    private static final int RISE_END = 250;
    private static final int DIALOGUE_TICK = 500;
    private static final int HALO_FULL_TICK = 596;

    private static final int CURTAIN_TICKS = 40;
    private static final int CURTAIN = 0x05070C;

    private static final Logger LOG = LoggerFactory.getLogger(ModId.MOD_ID);
    private static final Map<ResourceKey<Level>, Integer> DURATION = new HashMap<>();
    private static final Map<ResourceKey<Level>, Integer> STAGE = new HashMap<>();
    private static final Map<ResourceKey<Level>, Integer> LAST_TICK = new HashMap<>();
    private static final Set<ResourceKey<Level>> ACTIVE = new HashSet<>();

    private static final Set<ResourceKey<Level>> REVEALED = new HashSet<>();

    private static final Set<ResourceKey<Level>> QUEUED = new HashSet<>();

    private static final int DESCENT_SILENCE_TICKS = 60;

    private static final int WATCHDOG_DEFAULT = 200;

    @SubscribeEvent
    public static void onMoonDefeated(MoonDefeatedEvent event) {
        MoonEntity moon = event.getMoon();
        if (!(moon.level() instanceof ServerLevel level)) {
            return;
        }
        if (!arena(level) || moon.avatarSpawned() || !ACTIVE.add(level.dimension())) {
            return;
        }
        moon.markAvatarSpawned();
        REVEALED.remove(level.dimension());

        ensureAvatar(level, true);
        boolean played = false;
        for (ServerPlayer player : level.players()) {
            played |= playDescent(player);
        }
        if (!played) {
            LOG.warn("[ymondf] cutscene {} unavailable, revealing avatar instantly", CUTSCENE);
            reveal(level);
            return;
        }
        int wait = Math.max(1, DURATION.getOrDefault(level.dimension(), TOTAL_TICKS));
        scheduleReveal(level, wait);
    }

    private static boolean playDescent(ServerPlayer player) {
        try {
            if (Cutscenes.play(player, CUTSCENE)) {
                return true;
            }
            return Cutscenes.play(player, OLD_CUTSCENE);
        } catch (Exception exception) {
            LOG.error("[ymondf] cutscene {} failed to start", CUTSCENE, exception);
            return false;
        }
    }

    public static boolean forceDescent(ServerLevel level) {
        if (level == null || !arena(level)) {
            return false;
        }
        ResourceKey<Level> dimension = level.dimension();
        if (QUEUED.contains(dimension) || ACTIVE.contains(dimension) || primary(level) != null) {
            return false;
        }
        QUEUED.add(dimension);
        LOG.info("[ymondf] forceDescent queued, {} ticks of silence", DESCENT_SILENCE_TICKS);
        YmondfMod.services().get(TickScheduler.class)
                .after(DESCENT_SILENCE_TICKS, () -> beginQueuedDescent(level));
        return true;
    }

    private static void beginQueuedDescent(ServerLevel level) {
        ResourceKey<Level> dimension = level.dimension();
        if (!QUEUED.remove(dimension)) {

            return;
        }
        if (!arena(level) || ACTIVE.contains(dimension) || primary(level) != null) {
            LOG.info("[ymondf] descent queue released: avatar already on stage or dimension gone");
            return;
        }

        if (level.players().isEmpty()) {
            LOG.info("[ymondf] descent queue released: no players in arena");
            return;
        }
        MoonEntity moon = moonIn(level);
        if (moon != null && !moon.avatarSpawned()) {
            moon.markAvatarSpawned();
        }
        REVEALED.remove(dimension);
        ACTIVE.add(dimension);
        ensureAvatar(level, true);
        boolean played = false;
        for (ServerPlayer player : level.players()) {
            played |= playDescent(player);
        }
        if (!played) {
            LOG.warn("[ymondf] cutscene {} unavailable in forceDescent, revealing avatar instantly",
                    CUTSCENE);
            reveal(level);
            return;
        }
        int wait = Math.max(1, DURATION.getOrDefault(dimension, TOTAL_TICKS));
        scheduleReveal(level, wait);
        LOG.info("[ymondf] forceDescent started, timeline {} ticks", wait);
    }

    private static void scheduleReveal(ServerLevel level, int wait) {
        ResourceKey<Level> dimension = level.dimension();
        TickScheduler scheduler = YmondfMod.services().get(TickScheduler.class);
        scheduler.after(wait, () -> reveal(level));
        int margin = watchdogMargin();
        scheduler.after((long) wait + margin, () -> {
            if (ACTIVE.contains(dimension)) {
                LOG.warn("[ymondf] cutscene watchdog fired after {} ticks, forcing reveal",
                        wait + margin);
                reveal(level);
            }
        });
    }

    private static int watchdogMargin() {
        try {
            return YmondfConfig.CUTSCENE_WATCHDOG.get();
        } catch (RuntimeException ignored) {
            return WATCHDOG_DEFAULT;
        }
    }

    private static MoonEntity moonIn(ServerLevel level) {
        for (MoonEntity moon : level.getEntitiesOfClass(MoonEntity.class, ArenaEvents.SWEEP)) {
            return moon;
        }
        return null;
    }

    @SubscribeEvent
    public static void onCutsceneTick(CutsceneTickEvent event) {
        if (!isDescent(event.getCutscene())) {
            return;
        }
        if (!(event.getPlayer().level() instanceof ServerLevel level) || !arena(level)) {
            return;
        }
        ResourceKey<Level> dimension = level.dimension();
        if (REVEALED.contains(dimension)) {
            return;
        }
        int tick = event.getTick();
        int duration = event.getDuration();
        DURATION.put(dimension, duration);

        if (LAST_TICK.getOrDefault(dimension, -1) == tick) {
            return;
        }
        LAST_TICK.put(dimension, tick);
        applyTimeline(level, tick);
        if (tick >= duration - 1) {
            reveal(level);
        }
    }

    private static void applyTimeline(ServerLevel level, int tick) {
        ResourceKey<Level> dimension = level.dimension();
        MoonAvatarEntity avatar = primary(level);
        if (avatar != null) {
            int stage = STAGE.getOrDefault(dimension, 0);
            if (tick < FALL_START) {
                avatar.setAnim(MoonAvatarEntity.ANIM_NONE);
                avatar.setAlpha(0.0F);
                avatar.setHalo(0.0F);
            } else if (tick < APPEAR_END) {
                float progress = Mth.clamp((tick - FALL_START) / (float) (APPEAR_END - FALL_START),
                        0.0F, 1.0F);
                avatar.setAlpha(progress);

                avatar.setHalo(0.0F);
            } else {
                avatar.setAlpha(1.0F);
                if (stage < 1) {
                    STAGE.put(dimension, 1);
                    avatar.setAnim(MoonAvatarEntity.ANIM_LAND);
                    land(level);
                }
                if (tick >= RISE_END && stage < 2) {
                    STAGE.put(dimension, 2);
                    avatar.setAnim(MoonAvatarEntity.ANIM_NONE);
                }
                float halo;
                if (tick < RISE_END) {
                    halo = 0.0F;
                } else if (tick < DIALOGUE_TICK) {
                    halo = 0.5F * Mth.clamp((tick - RISE_END) / 130.0F, 0.0F, 1.0F);
                } else if (tick < HALO_FULL_TICK) {
                    halo = 0.5F;
                } else {
                    halo = 1.0F;
                }
                avatar.setHalo(halo);
            }
        }
        if (tick >= DIALOGUE_TICK && STAGE.getOrDefault(dimension, 0) < 3) {
            STAGE.put(dimension, 3);
            darken(level);
        }
        if (tick >= HALO_FULL_TICK && STAGE.getOrDefault(dimension, 0) < 4) {
            STAGE.put(dimension, 4);
            MoonAvatarEntity current = primary(level);
            if (current != null) {
                current.setHalo(1.0F);
            }
        }
    }

    private static void land(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, new ShakePayload(1.2F, 18));
        }
        level.playSound(null, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z,
                SoundEvents.GENERIC_EXPLODE, SoundSource.NEUTRAL, 5.0F, 0.35F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, ArenaBuilder.CENTER.x,
                ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z, 90, 2.6D, 0.7D, 2.6D, 0.22D);
        level.sendParticles(ParticleTypes.END_ROD, ArenaBuilder.CENTER.x,
                ArenaBuilder.CENTER.y + 0.5D, ArenaBuilder.CENTER.z, 70, 1.6D, 0.8D, 1.6D, 0.35D);
        level.sendParticles(ParticleTypes.FLASH, ArenaBuilder.CENTER.x,
                ArenaBuilder.CENTER.y + 1.0D, ArenaBuilder.CENTER.z, 3, 0.8D, 0.8D, 0.8D, 0.0D);
    }

    private static void darken(ServerLevel level) {
        level.playSound(null, ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y + 1.0D,
                ArenaBuilder.CENTER.z, SoundEvents.BELL_RESONATE, SoundSource.NEUTRAL, 3.0F, 0.7F);
        MoonAvatarEntity avatar = primary(level);
        if (avatar != null) {
            avatar.setCast(30);
        }
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, new FadePayload(1.0F, CURTAIN_TICKS, CURTAIN));
            if (!Dialogues.isTalking(player)) {
                LOG.info("[ymondf] dialogue {} -> {}", DIALOGUE, Dialogues.start(player, DIALOGUE));
            }
        }
    }

    @SubscribeEvent
    public static void onCutsceneFinished(CutsceneFinishedEvent event) {
        if (!isDescent(event.getCutscene())) {
            return;
        }
        if (!(event.getPlayer().level() instanceof ServerLevel level) || !arena(level)) {
            return;
        }

        reveal(level);
    }

    private static void reveal(ServerLevel level) {
        ResourceKey<Level> dimension = level.dimension();
        MoonAvatarEntity avatar = ensureAvatar(level, false);
        if (avatar != null) {
            avatar.setAlpha(1.0F);
            avatar.setHalo(1.0F);
            avatar.setAnim(MoonAvatarEntity.ANIM_NONE);
            avatar.setDormant(false);
        }
        for (ServerPlayer player : level.players()) {
            PacketDistributor.sendToPlayer(player, new FadePayload(0.0F, CURTAIN_TICKS, CURTAIN));
        }
        ACTIVE.remove(dimension);
        STAGE.remove(dimension);
        LAST_TICK.remove(dimension);
        REVEALED.add(dimension);
        LOG.info("[ymondf] moon avatar engaged at arena centre");
    }

    private static MoonAvatarEntity ensureAvatar(ServerLevel level, boolean hidden) {
        MoonAvatarEntity existing = primary(level);
        if (existing != null) {
            if (hidden) {
                existing.setAlpha(0.0F);
                existing.setHalo(0.0F);
                existing.setAnim(MoonAvatarEntity.ANIM_NONE);
                existing.setDormant(true);
            }
            return existing;
        }
        MoonAvatarEntity avatar = ModArenaEntities.AVATAR.get().create(level);
        if (avatar == null) {
            return null;
        }
        avatar.moveTo(ArenaBuilder.CENTER.x, ArenaBuilder.CENTER.y, ArenaBuilder.CENTER.z, 180.0F, 0.0F);
        avatar.setAlpha(hidden ? 0.0F : 1.0F);
        avatar.setHalo(hidden ? 0.0F : 1.0F);
        avatar.setAnim(MoonAvatarEntity.ANIM_NONE);
        avatar.setDormant(hidden);
        level.addFreshEntity(avatar);
        return avatar;
    }

    private static MoonAvatarEntity primary(ServerLevel level) {
        for (MoonAvatarEntity avatar : level.getEntitiesOfClass(MoonAvatarEntity.class,
                ArenaEvents.SWEEP)) {
            if (!avatar.isClone()) {
                return avatar;
            }
        }
        return null;
    }

    private static boolean arena(ServerLevel level) {
        return level.dimension().location().equals(ArenaBuilder.DIMENSION);
    }

    private static boolean isDescent(ResourceLocation id) {
        return CUTSCENE.equals(id) || OLD_CUTSCENE.equals(id);
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        ACTIVE.clear();
        QUEUED.clear();
        DURATION.clear();
        STAGE.clear();
        LAST_TICK.clear();
        REVEALED.clear();
    }

    private MoonAvatarRitual() {
    }
}
