package com.mornfire.ymondf.client;

import com.mornfire.gmld.storystate.StoryProgress;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import com.mornfire.ymondf.sim.progress.ProgressKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class AdventureMusic {
    private static final String DAY_TRACK = "music/adventure_calm";
    private static final String NIGHT_TRACK = "music/adventure_night";
    private static final int NIGHT_START = 13000;
    private static final int NIGHT_END = 23000;
    private static final double COMBAT_RANGE = 64.0D;

    private static boolean installed;
    private static SimpleSoundInstance current;
    private static String currentTrack = "";

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(AdventureMusic::onClientTick);
        NeoForge.EVENT_BUS.addListener(AdventureMusic::onLoggingOut);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        stop();
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            stop();
            return;
        }
        Level level = minecraft.level;
        if (!level.dimension().equals(Level.OVERWORLD)) {
            stop();
            return;
        }
        if (!StoryProgress.of(minecraft.player).hasFlag(ProgressKeys.MUTATION)) {
            stop();
            return;
        }
        if (inCombat(minecraft)) {
            stop();
            return;
        }
        String track = isNight(level) ? NIGHT_TRACK : DAY_TRACK;
        if (track.equals(currentTrack) && current != null
                && minecraft.getSoundManager().isActive(current)) {
            return;
        }
        play(minecraft, track);
    }

    private static boolean inCombat(Minecraft minecraft) {
        double range = COMBAT_RANGE * COMBAT_RANGE;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if ((entity instanceof MoonAvatarEntity || entity instanceof WindlessEntity)
                    && entity.isAlive() && entity.distanceToSqr(minecraft.player) <= range) {
                return true;
            }
        }
        return false;
    }

    private static boolean isNight(Level level) {
        int time = (int) (level.getDayTime() % 24000L);
        return time >= NIGHT_START && time <= NIGHT_END;
    }

    private static void play(Minecraft minecraft, String track) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, track));
        if (sound == null) {
            return;
        }
        stop();
        current = new SimpleSoundInstance(sound.getLocation(), SoundSource.MUSIC,
                ClientAudioPrefs.musicVolume(), 1.0F, RandomSource.create(),
                true, 0, net.minecraft.client.resources.sounds.SoundInstance.Attenuation.NONE,
                0.0D, 0.0D, 0.0D, true);
        currentTrack = track;
        minecraft.getSoundManager().play(current);
    }

    private static void stop() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current = null;
        }
        currentTrack = "";
    }

    private AdventureMusic() {
    }
}
