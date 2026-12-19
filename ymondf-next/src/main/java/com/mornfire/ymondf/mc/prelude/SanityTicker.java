package com.mornfire.ymondf.mc.prelude;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.TrueDamage;
import com.mornfire.ymondf.mc.progress.StoryProgressFlags;
import com.mornfire.ymondf.mc.registry.ModAttachments;
import com.mornfire.ymondf.mc.registry.ModDataComponents;
import com.mornfire.ymondf.mc.registry.ModItems;
import com.mornfire.ymondf.sim.prelude.SanityClock;
import com.mornfire.ymondf.sim.prelude.SanityLedger;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

@EventBusSubscriber(modid = ModId.MOD_ID)
public final class SanityTicker {

    private static final int NIGHT_START = 13000;
    private static final int NIGHT_END = 23000;

    private static final int PAGE_FIRST = 109;
    private static final int PAGE_LAST = 116;

    private static final int ZERO_EFFECT_TICKS = 100;
    private static final float ZERO_DAMAGE = 0.5F;
    private static final int ZERO_SLOW_AMPLIFIER = 1;
    private static final int ZERO_WEAKNESS_AMPLIFIER = 0;

    private static final int WHISPER_MIN = 20 * 20;
    private static final int WHISPER_MAX = 20 * 40;
    private static final int BREATH_MIN = 20 * 30;
    private static final int BREATH_MAX = 20 * 60;
    private static final float WHISPER_VOLUME_BASE = 0.5F;
    private static final float WHISPER_VOLUME_RANGE = 0.3F;
    private static final float WHISPER_PITCH_BASE = 0.85F;
    private static final float WHISPER_PITCH_RANGE = 0.3F;
    private static final float BREATH_VOLUME_BASE = 0.6F;
    private static final float BREATH_VOLUME_RANGE = 0.3F;
    private static final float BREATH_PITCH_BASE = 0.8F;
    private static final float BREATH_PITCH_RANGE = 0.2F;

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (player.tickCount % SanityLedger.STEP != 0) {
            return;
        }
        StoryProgressFlags flags = StoryProgressFlags.of(player);
        if (!flags.has(ProgressKeys.MUTATION)) {

            if (flags.counter(ProgressKeys.SANITY) != SanityLedger.MAX) {
                flags.setCounter(ProgressKeys.SANITY, SanityLedger.MAX);
            }
            return;
        }
        SanityClock clock = player.getData(ModAttachments.SANITY);
        clock.advance(SanityLedger.STEP);

        SanityLedger ledger = new SanityLedger(flags, store(flags));
        ledger.settlePages(countHeld(player));
        ledger.tickAmbient(nearLight(player), isNight(player.level()), nightFactor(player.level()));
        if (ledger.zeroed()) {
            zeroPenalty(player);
        }
        voices(player, clock, flags);
    }

    private static SanityLedger.Store store(StoryProgressFlags flags) {
        return new SanityLedger.Store() {
            @Override
            public int get() {
                return flags.counter(ProgressKeys.SANITY);
            }

            @Override
            public void set(int value) {
                flags.setCounter(ProgressKeys.SANITY, value);
            }
        };
    }

    private static void zeroPenalty(ServerPlayer player) {
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                ZERO_EFFECT_TICKS, ZERO_SLOW_AMPLIFIER, false, false));
        player.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,
                ZERO_EFFECT_TICKS, ZERO_WEAKNESS_AMPLIFIER, false, false));
        if (player.level() instanceof ServerLevel level) {
            TrueDamage.hit(level, player, null, ZERO_DAMAGE);
        }
    }

    private static void voices(ServerPlayer player, SanityClock clock, StoryProgressFlags flags) {
        int sanity = flags.counter(ProgressKeys.SANITY);
        if (sanity < SanityLedger.WHISPER_BELOW) {
            if (clock.nextWhisper == 0) {
                clock.nextWhisper = clock.clock + interval(player.getRandom(), WHISPER_MIN, WHISPER_MAX);
            }
            if (clock.clock >= clock.nextWhisper) {
                float volume = WHISPER_VOLUME_BASE + player.getRandom().nextFloat() * WHISPER_VOLUME_RANGE;
                float pitch = WHISPER_PITCH_BASE + player.getRandom().nextFloat() * WHISPER_PITCH_RANGE;
                playTo(player, "prelude_whisper", volume, pitch);
                clock.nextWhisper = clock.clock + interval(player.getRandom(), WHISPER_MIN, WHISPER_MAX);
            }
        } else {
            clock.nextWhisper = 0;
        }
        if (sanity < SanityLedger.BREATH_BELOW) {
            if (clock.nextBreath == 0) {
                clock.nextBreath = clock.clock + interval(player.getRandom(), BREATH_MIN, BREATH_MAX);
            }
            if (clock.clock >= clock.nextBreath) {
                float volume = BREATH_VOLUME_BASE + player.getRandom().nextFloat() * BREATH_VOLUME_RANGE;
                float pitch = BREATH_PITCH_BASE + player.getRandom().nextFloat() * BREATH_PITCH_RANGE;
                playTo(player, "prelude_breath", volume, pitch);
                clock.nextBreath = clock.clock + interval(player.getRandom(), BREATH_MIN, BREATH_MAX);
            }
        } else {
            clock.nextBreath = 0;
        }
    }

    private static void playTo(ServerPlayer player, String id, float volume, float pitch) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT
                .getOptional(ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, id)).orElse(null);
        if (sound != null) {
            player.playNotifySound(sound, SoundSource.AMBIENT, volume, pitch);
        }
    }

    private static int interval(RandomSource random, int min, int max) {
        return min + random.nextInt(max - min + 1);
    }

    private static boolean nearLight(ServerPlayer player) {
        Level level = player.level();
        int feet = level.getBrightness(LightLayer.BLOCK, player.blockPosition());
        int head = level.getBrightness(LightLayer.BLOCK, player.blockPosition().above());
        return Math.max(feet, head) >= 8;
    }

    private static boolean isNight(Level level) {
        int time = (int) (level.getDayTime() % 24000L);
        return time >= NIGHT_START && time <= NIGHT_END;
    }

    private static double nightFactor(Level level) {
        int time = (int) (level.getDayTime() % 24000L);
        if (time < NIGHT_START || time > NIGHT_END) {
            return 0.0D;
        }
        int middle = (NIGHT_START + NIGHT_END) / 2;
        int half = (NIGHT_END - NIGHT_START) / 2;
        return 1.0D - Math.abs(time - middle) / (double) half;
    }

    private static int countHeld(ServerPlayer player) {
        List<Integer> seen = new ArrayList<>(4);
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            collect(player.getInventory().getItem(slot), seen);
        }
        collect(player.getOffhandItem(), seen);
        return seen.size();
    }

    private static void collect(ItemStack stack, List<Integer> seen) {
        if (!stack.is(ModItems.FRAGMENT.get())) {
            return;
        }
        Integer number = stack.get(ModDataComponents.FRAGMENT_NUMBER.get());
        if (number != null && number >= PAGE_FIRST && number <= PAGE_LAST && !seen.contains(number)) {
            seen.add(number);
        }
    }

    private SanityTicker() {
    }
}
