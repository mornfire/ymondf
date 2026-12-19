package com.mornfire.ymondf.mc.net;

import java.util.List;

public final class PayloadGuards {

    public static final int MAX_LIST_ENTRIES = 256;

    public static final int MAX_SCATTER_TEXT = 512;

    public static final int MAX_PAGE_INDEX = 1024;

    public static final int MAX_SKILL_FX_KIND = 8;

    public static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }

    public static <T> List<T> truncate(List<T> values, int max) {
        if (values == null || values.isEmpty()) {
            return List.of();
        }
        int limit = Math.max(0, max);
        if (values.size() <= limit) {
            return List.copyOf(values);
        }
        return List.copyOf(values.subList(0, limit));
    }

    public static String truncate(String text, int max) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        int limit = Math.max(0, max);
        if (text.length() <= limit) {
            return text;
        }
        return text.substring(0, limit);
    }

    private PayloadGuards() {
    }
}
