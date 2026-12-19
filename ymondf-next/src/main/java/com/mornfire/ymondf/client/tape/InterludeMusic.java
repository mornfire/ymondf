package com.mornfire.ymondf.client.tape;

import com.mornfire.ymondf.client.ClientAudioPrefs;
import com.mornfire.ymondf.core.ModId;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/**
 * 幕间十二卷配乐：审听带界面打开时按当前卷循环播放，离屏即停。
 */
public final class InterludeMusic {

    private static SoundInstance current;
    private static String currentVolume = "";

    public static void play(String volumeId) {
        if (volumeId == null || volumeId.isEmpty()) {
            stop();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (volumeId.equals(currentVolume) && current != null
                && minecraft.getSoundManager().isActive(current)) {
            return;
        }
        stop();
        String track = "music/interlude/" + volumeId;
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, track));
        if (sound == null) {
            return;
        }
        SimpleSoundInstance instance = new SimpleSoundInstance(sound.getLocation(), SoundSource.MUSIC,
                ClientAudioPrefs.musicVolume(), 1.0F, RandomSource.create(), true, 0,
                SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
        currentVolume = volumeId;
        current = instance;
        minecraft.getSoundManager().play(instance);
    }

    public static void stop() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current = null;
        }
        currentVolume = "";
    }

    public static String currentVolume() {
        return currentVolume;
    }

    private InterludeMusic() {
    }
}
