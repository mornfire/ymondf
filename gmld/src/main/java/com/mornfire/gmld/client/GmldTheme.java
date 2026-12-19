package com.mornfire.gmld.client;

import com.mornfire.gmld.Gmld;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;

public final class GmldTheme {

    public static final ResourceLocation ROUNDED =
            ResourceLocation.fromNamespaceAndPath(Gmld.MOD_ID, "rounded");

    public static final int TEXT = 0xFFF2F7FF;
    public static final int TEXT_DIM = 0xFFAFC0DA;
    public static final int ACCENT = 0xFF9FD8FF;
    public static final int NAME = 0xFFE8D8A8;
    public static final int UNKNOWN = 0xFF9AA6BA;

    public static Component rounded(Component text) {
        return text.copy().withStyle(Style.EMPTY.withFont(ROUNDED));
    }

    public static Component rounded(String literal) {
        return Component.literal(literal).withStyle(Style.EMPTY.withFont(ROUNDED));
    }

    private GmldTheme() {}
}
