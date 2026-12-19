package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.WindlessEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class WindlessMusic {
    private static final ResourceLocation PHASE_ONE =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "music/windless_phase1");
    private static final ResourceLocation PHASE_TWO =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "music/windless_phase2");
    private static final double RANGE = 96.0D;
    private static final float PHASE_TWO_PITCH = 1.05F;

    private static boolean installed;
    private static ResourceLocation currentTrack = PHASE_ONE;
    private static SimpleSoundInstance playing;
    private static int cooldown;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(WindlessMusic::onClientTick);
        NeoForge.EVENT_BUS.addListener(WindlessMusic::onLoggingOut);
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
        WindlessEntity boss = nearbyBoss(minecraft);
        if (boss == null) {
            stop();
            return;
        }
        ResourceLocation wanted = boss.syncedPhaseTwo() ? PHASE_TWO : PHASE_ONE;
        if (!wanted.equals(currentTrack)) {
            currentTrack = wanted;
            stop();
        }
        if (playing != null && minecraft.getSoundManager().isActive(playing)) {
            return;
        }
        if (cooldown-- > 0) {
            return;
        }
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(currentTrack);
        if (sound == null) {
            cooldown = 200;
            return;
        }
        float pitch = currentTrack.equals(PHASE_TWO) ? PHASE_TWO_PITCH : 1.0F;
        playing = new SimpleSoundInstance(sound.getLocation(), SoundSource.MUSIC,
                ClientAudioPrefs.battleVolume(), pitch, RandomSource.create(),
                true, 0, SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
        minecraft.getSoundManager().play(playing);
        cooldown = 40;
    }

    private static WindlessEntity nearbyBoss(Minecraft minecraft) {
        double range = RANGE * RANGE;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof WindlessEntity boss && boss.isAlive()
                    && boss.distanceToSqr(minecraft.player) <= range) {
                return boss;
            }
        }
        return null;
    }

    private static void stop() {
        if (playing != null) {
            Minecraft.getInstance().getSoundManager().stop(playing);
            playing = null;
        }
        cooldown = 0;
    }

    private WindlessMusic() {
    }
}
