package com.mornfire.ymondf.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.util.Mth;
import net.neoforged.fml.loading.FMLPaths;

public final class ClientAudioPrefs {
    private static final String FILE_NAME = "ymondf-client.json";

    private static final float DEFAULT_MUSIC = 0.7F;

    private static final float DEFAULT_BATTLE = 1.0F;

    private static final float DEFAULT_AMBIENT = 0.12F;

    private static float music = DEFAULT_MUSIC;
    private static float battle = DEFAULT_BATTLE;
    private static float ambient = DEFAULT_AMBIENT;
    private static boolean loaded;

    public static void install() {
        if (loaded) {
            return;
        }
        loaded = true;
        load();
    }

    public static float musicVolume() {
        return music;
    }

    public static float battleVolume() {
        return battle;
    }

    public static float ambientVolume() {
        return ambient;
    }

    public static void setMusicVolume(float value) {
        music = clamp(value);
        save();
    }

    public static void setBattleVolume(float value) {
        battle = clamp(value);
        save();
    }

    public static void setAmbientVolume(float value) {
        ambient = clamp(value);
        save();
    }

    private static float clamp(float value) {
        return Float.isFinite(value) ? Mth.clamp(value, 0.0F, 1.0F) : 0.0F;
    }

    private static void load() {
        Path path = path();
        if (!Files.isRegularFile(path)) {
            return;
        }
        try {
            JsonObject root = JsonParser.parseString(Files.readString(path)).getAsJsonObject();
            music = read(root, "music", DEFAULT_MUSIC);
            battle = read(root, "battle", DEFAULT_BATTLE);
            ambient = read(root, "ambient", DEFAULT_AMBIENT);
        } catch (Exception ignored) {

            music = DEFAULT_MUSIC;
            battle = DEFAULT_BATTLE;
            ambient = DEFAULT_AMBIENT;
        }
    }

    private static float read(JsonObject root, String key, float fallback) {
        if (!root.has(key) || !root.get(key).isJsonPrimitive()) {
            return fallback;
        }
        try {
            return clamp(root.get(key).getAsFloat());
        } catch (RuntimeException ignored) {
            return fallback;
        }
    }

    private static void save() {
        Path path = path();
        try {
            JsonObject root = new JsonObject();
            root.addProperty("music", music);
            root.addProperty("battle", battle);
            root.addProperty("ambient", ambient);
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(path, root.toString());
        } catch (IOException ignored) {

        }
    }

    private static Path path() {
        return FMLPaths.CONFIGDIR.get().resolve(FILE_NAME);
    }

    private ClientAudioPrefs() {
    }
}
