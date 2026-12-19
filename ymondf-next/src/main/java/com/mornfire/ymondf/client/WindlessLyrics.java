package com.mornfire.ymondf.client;

import com.mornfire.ymondf.mc.net.WindlessLyricView;
import net.minecraft.network.chat.Component;

public final class WindlessLyrics {
    public static final int LINE_COUNT = 8;

    public static final int DEFAULT_HOLD_TICKS = 60;
    private static final String KEY_PREFIX = "ymondf.windless.lyric.";

    private static boolean installed;

    public static void install() {
        installed = true;
    }

    public static int lineNumber(int skillIndex) {
        return Math.floorMod(skillIndex, LINE_COUNT) + 1;
    }

    public static String text(int line) {
        return Component.translatable(KEY_PREFIX + line).getString();
    }

    public static int holdTicks(int requested) {
        return Math.max(20, requested);
    }

    public static void show(int line, int holdTicks) {
        WindlessLyricView.Holder.show(line, holdTicks(holdTicks));
    }

    private WindlessLyrics() {
    }
}
