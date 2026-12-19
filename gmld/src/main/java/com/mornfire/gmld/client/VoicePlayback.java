package com.mornfire.gmld.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

public final class VoicePlayback {

    private static net.minecraft.client.resources.sounds.SoundInstance current;

    public static void play(ResourceLocation voice) {
        if (voice == null) {
            return;
        }
        stop();
        SoundEvent event = pick(voice);
        if (event == null) {
            org.slf4j.LoggerFactory.getLogger("gmld")
                    .warn("[gmld] voice not registered: {}", voice);
            return;
        }
        current = SimpleSoundInstance.forUI(event, 1.0F, 1.0F);
        Minecraft.getInstance().getSoundManager().play(current);
    }

    public static void stop() {
        if (current == null) {
            return;
        }
        Minecraft.getInstance().getSoundManager().stop(current);
        current = null;
    }

    private static SoundEvent pick(ResourceLocation voice) {
        String path = voice.getPath();
        String name = path.startsWith("voice/") ? path.substring("voice/".length()) : path;
        String language = Minecraft.getInstance().getLanguageManager().getSelected();
        for (String prefix : candidates(language)) {
            SoundEvent candidate = BuiltInRegistries.SOUND_EVENT.get(
                    ResourceLocation.fromNamespaceAndPath(voice.getNamespace(),
                            prefix + "/" + name));
            if (candidate != null) {
                return candidate;
            }
        }
        return BuiltInRegistries.SOUND_EVENT.get(voice);
    }

    private static String[] candidates(String language) {
        if (language.startsWith("en")) {
            return new String[]{"voice_en", "voice"};
        }
        if (language.startsWith("ja")) {
            return new String[]{"voice_ja", "voice_en", "voice"};
        }
        if (language.startsWith("ko")) {
            return new String[]{"voice_ko", "voice_en", "voice"};
        }
        if (language.startsWith("zh_tw") || language.startsWith("zh_hk")) {
            return new String[]{"voice_tw", "voice"};
        }
        return new String[]{"voice", "voice_en"};
    }

    private VoicePlayback() {}
}
