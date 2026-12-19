package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.combat.MoonPhases;
import com.mornfire.ymondf.mc.entity.MoonAvatarEntity;
import com.mornfire.ymondf.mc.entity.MoonEntity;
import com.mornfire.ymondf.mc.world.ArenaBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.SelectMusicEvent;
import net.neoforged.neoforge.common.NeoForge;

public final class MoonPhaseMusic {
    private static final int CROSSFADE_TICKS = 80;
    private static final int ACTIVE_GRACE = CROSSFADE_TICKS + 20;

    private static final List<FadingSection> SECTIONS = new ArrayList<>();
    private static FadingSection current;
    private static MoonPhases playing;
    private static int ticks;
    private static int ambientTimer;
    private static ResourceLocation dimension;
    private static boolean installed;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(MoonPhaseMusic::onClientTick);
        NeoForge.EVENT_BUS.addListener(MoonPhaseMusic::onSelectMusic);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        ticks++;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            silence();
            dimension = null;
            return;
        }

        if (minecraft.player.isDeadOrDying()) {
            silence();
            return;
        }
        ResourceLocation now = minecraft.level.dimension().location();
        if (dimension != null && !dimension.equals(now)) {
            silence();
        }
        dimension = now;

        SECTIONS.removeIf(section -> section != current && !section.isSounding(minecraft));
        if (!now.equals(ArenaBuilder.DIMENSION)) {
            silence();
            return;
        }

        if (--ambientTimer <= 0) {
            ambientTimer = 220 + minecraft.level.random.nextInt(160);
            minecraft.level.playLocalSound(minecraft.player.getX(), minecraft.player.getY(),
                    minecraft.player.getZ(), net.minecraft.sounds.SoundEvents.AMBIENT_CAVE.value(),
                    net.minecraft.sounds.SoundSource.AMBIENT, ClientAudioPrefs.ambientVolume(),
                    0.5F + minecraft.level.random.nextFloat() * 0.2F, false);
        }
        MoonPhases phase = findPhase(minecraft);
        if (phase == null) {
            silence();
            return;
        }
        if (phase == playing && current != null && current.isSounding(minecraft)) {
            return;
        }
        playing = phase;
        for (FadingSection section : SECTIONS) {
            section.fadeTo(0.0F);
        }
        SoundEvent sound = sound(phase);
        if (sound == null) {
            return;
        }
        current = new FadingSection(sound);
        SECTIONS.add(current);
        minecraft.getSoundManager().play(current);
    }

    public static void onSelectMusic(SelectMusicEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null
                && minecraft.player.level().dimension().location().equals(ArenaBuilder.DIMENSION)) {
            event.setMusic(null);
        }
    }

    private static MoonPhases findPhase(Minecraft minecraft) {
        if (minecraft.level == null) {
            return null;
        }

        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof MoonAvatarEntity avatar && avatar.isAlive()) {
                return null;
            }
        }
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof MoonEntity moon && moon.isAlive() && !moon.isDefeated()) {
                return moon.phase();
            }
        }
        return null;
    }

    private static SoundEvent sound(MoonPhases phase) {
        String path = switch (phase) {
            case NEW_MOON -> "moon_phase.s1";
            case FIRST_QUARTER -> "moon_phase.s2";
            case FULL_MOON -> "moon_phase.s3";
            case LAST_QUARTER -> "moon_phase.s4";
        };
        return BuiltInRegistries.SOUND_EVENT.get(
                ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, path));
    }

    private static void silence() {
        playing = null;
        current = null;
        for (FadingSection section : SECTIONS) {
            section.fadeTo(0.0F);
        }
    }

    private static final class FadingSection extends AbstractSoundInstance
            implements TickableSoundInstance {
        private final float peak;
        private final float step;
        private final int born;
        private float fade;
        private boolean stopping;

        private FadingSection(SoundEvent event) {
            super(event, SoundSource.MUSIC, RandomSource.create());
            this.peak = ClientAudioPrefs.musicVolume();
            this.step = this.peak / CROSSFADE_TICKS;
            this.born = ticks;
            this.volume = 1.0F;
            this.looping = true;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        private void fadeTo(float target) {
            this.stopping = target <= 0.0F;
        }

        private boolean isSounding(Minecraft minecraft) {
            return !isStopped() && (ticks - this.born < ACTIVE_GRACE
                    || minecraft.getSoundManager().isActive(this));
        }

        @Override
        public void tick() {
            float target = this.stopping ? 0.0F : this.peak;
            if (this.fade < target) {
                this.fade = Math.min(target, this.fade + this.step);
            } else if (this.fade > target) {
                this.fade = Math.max(target, this.fade - this.step);
            }
        }

        @Override
        public float getVolume() {
            return super.getVolume() * Mth.clamp(this.fade, 0.0F, 1.0F);
        }

        @Override
        public boolean isStopped() {
            return this.stopping && this.fade <= 0.001F;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }

    private MoonPhaseMusic() {
    }
}
