package com.mornfire.ymondf.client.tape;

import com.mornfire.ymondf.mc.registry.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class TapePlayer {

    private static SoundInstance current;
    private static long endTick;
    private static float length = 10.0F;

    public static void play(String voiceId, float seconds) {
        stop();
        ResourceLocation id = ResourceLocation.tryParse(voiceId);
        if (id == null) {
            return;
        }
        SoundEvent event = ModSounds.event(id.getPath());
        if (event == null) {
            return;
        }
        SimpleSoundInstance instance = SimpleSoundInstance.forUI(event, 1.0F);
        Minecraft.getInstance().getSoundManager().play(instance);
        current = instance;
        length = seconds > 0.0F ? seconds : 12.0F;
        endTick = ticks() + (long) (length * 20.0F);
    }

    public static void stop() {
        if (current != null) {
            Minecraft.getInstance().getSoundManager().stop(current);
            current = null;
        }
    }

    public static boolean playing() {
        if (current == null) {
            return false;
        }
        if (ticks() >= endTick) {
            current = null;
            return false;
        }
        return true;
    }

    public static float length() {
        return length;
    }

    private static long ticks() {
        if (Minecraft.getInstance().level == null) {
            return 0L;
        }
        return Minecraft.getInstance().level.getGameTime();
    }

    private TapePlayer() {
    }
}
