package com.mornfire.gmld.dialogue.client;

import com.mornfire.gmld.dialogue.DialogueMode;
import com.mornfire.gmld.dialogue.net.DialogueOpenPayload;
import com.mornfire.gmld.dialogue.net.DialogueSelectPayload;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public final class ClientDialogues {
    @Nullable
    private static DialoguePanel panel;
    private static boolean lockMovement;

    public static boolean lockMovement() {
        return lockMovement;
    }

    @Nullable
    public static DialoguePanel panel() {
        return panel;
    }

    public static void open(DialogueOpenPayload payload) {
        playVoice(payload.voice());
        boolean cinematic = payload.mode() == DialogueMode.CINEMATIC;
        boolean blocking = cinematic || payload.input().isPresent();
        lockMovement = cinematic || payload.lockMovement();
        Minecraft minecraft = Minecraft.getInstance();
        if (blocking) {
            panel = null;
            minecraft.setScreen(new DialogueScreen(payload));
            return;
        }
        panel = new DialoguePanel(payload);
        if (minecraft.screen instanceof DialogueScreen) {
            minecraft.setScreen(null);
        }
    }

    private static void playVoice(Optional<ResourceLocation> voice) {
        voice.ifPresent(com.mornfire.gmld.client.VoicePlayback::play);
    }

    public static void close() {
        panel = null;
        lockMovement = false;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen instanceof DialogueScreen) {
            minecraft.setScreen(null);
        }
    }

    public static void tick() {
        if (panel != null) {
            panel.tick();
        }
    }

    public static void select(int index) {
        PacketDistributor.sendToServer(new DialogueSelectPayload(index));
    }

    private ClientDialogues() {}
}
