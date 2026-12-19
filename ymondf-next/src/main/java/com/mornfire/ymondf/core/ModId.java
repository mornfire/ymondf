package com.mornfire.ymondf.core;

public final class ModId {
    public static final String MOD_ID = "ymondf";

    public static String path(String... parts) {
        return String.join("/", parts);
    }

    public static String translationKey(String... parts) {
        return MOD_ID + "." + String.join(".", parts);
    }

    public static String data(String... parts) {
        return path(parts);
    }

    private ModId() {
    }
}
