package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class LyricsSync {
    private static final ResourceLocation THEME =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "music/moon_battle_theme");

    private static final double[][] TIME = {
        {9.0, 4.5}, {13.5, 4.5}, {18.0, 4.5}, {22.5, 4.5}, {27.0, 4.5},
        {36.5, 4.0}, {40.5, 4.0}, {44.5, 4.0}, {48.5, 4.0},
        {53.5, 3.5}, {57.0, 3.5}, {60.5, 3.5}, {64.0, 4.0},
        {69.5, 4.0}, {73.5, 4.0}, {77.5, 4.0}, {81.5, 5.0},
        {88.0, 5.0}, {93.0, 6.0},
    };

    private static final String[] KEYS = {
        "ymondf.moon.mono.1", "ymondf.moon.mono.2", "ymondf.moon.mono.3",
        "ymondf.moon.mono.4", "ymondf.moon.mono.5",
        "ymondf.moon.lyric.v1", "ymondf.moon.lyric.v2", "ymondf.moon.lyric.v3",
        "ymondf.moon.lyric.v4",
        "ymondf.moon.lyric.p1", "ymondf.moon.lyric.p2", "ymondf.moon.lyric.p3",
        "ymondf.moon.lyric.p4",
        "ymondf.moon.lyric.c1", "ymondf.moon.lyric.c2", "ymondf.moon.lyric.c3",
        "ymondf.moon.lyric.c4",
        "ymondf.moon.lyric.b1", "ymondf.moon.lyric.b2",
    };

    private static boolean installed;
    private static boolean active;
    private static long startedMillis;
    private static int lastIndex = -2;
    private static SimpleSoundInstance music;
    private static ResourceLocation dimension;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(LyricsSync::onClientTick);
        NeoForge.EVENT_BUS.addListener(LyricsSync::onRender);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        FloatingText.tick();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.level == null) {
            stop();
            FloatingText.clear();
            dimension = null;
            return;
        }
        if (minecraft.player.isDeadOrDying()) {
            stop();
            FloatingText.clear();
            return;
        }
        ResourceLocation now = minecraft.level.dimension().location();
        if (dimension != null && !dimension.equals(now)) {
            stop();
            FloatingText.clear();
        }
        dimension = now;

        boolean avatar = hasAvatar(minecraft);
        if (avatar && !active) {
            if (!playTheme()) {
                return;
            }
            active = true;
            startedMillis = Util.getMillis();
            lastIndex = -2;
            FloatingText.clear();
        }
        if (!avatar && active) {
            stop();
            FloatingText.clear();
            return;
        }
        if (active && (music == null || !minecraft.getSoundManager().isActive(music))) {
            if (playTheme()) {
                startedMillis = Util.getMillis();
                lastIndex = -2;
            }
        }
        if (!active) {
            return;
        }
        int index = slotAt(elapsedSeconds());
        if (index == lastIndex) {
            return;
        }
        lastIndex = index;
        if (index < 0) {
            return;
        }
        String text = Component.translatable(KEYS[index]).getString();
        int hold = (int) Math.round(TIME[index][1] * 20.0D);
        FloatingText.spawn(text, hold);
    }

    public static void onRender(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) {
            return;
        }
        FloatingText.render(event.getGuiGraphics(), minecraft.font);
    }

    private static boolean hasAvatar(Minecraft minecraft) {
        if (minecraft.level == null || minecraft.player == null) {
            return false;
        }
        double range = 96.0D * 96.0D;
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof MoonAvatarEntity avatar && avatar.isAlive()
                    && avatar.distanceToSqr(minecraft.player) <= range) {
                return true;
            }
        }
        return false;
    }

    private static int slotAt(double elapsed) {
        for (int index = 0; index < TIME.length; index++) {
            double start = TIME[index][0];
            if (elapsed >= start && elapsed < start + TIME[index][1]) {
                return index;
            }
        }
        return -1;
    }

    private static double elapsedSeconds() {
        return (Util.getMillis() - startedMillis) / 1000.0D;
    }

    private static boolean playTheme() {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(THEME);
        if (sound == null) {
            return false;
        }
        stop();
        music = new SimpleSoundInstance(sound.getLocation(), net.minecraft.sounds.SoundSource.MUSIC,
                ClientAudioPrefs.battleVolume(), 1.0F, net.minecraft.util.RandomSource.create(),
                true, 0, SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
        Minecraft.getInstance().getSoundManager().play(music);
        return true;
    }

    private static void stop() {
        if (music != null) {
            Minecraft.getInstance().getSoundManager().stop(music);
            music = null;
        }
        active = false;
        startedMillis = 0L;
        lastIndex = -2;
    }

    private LyricsSync() {
    }
}
