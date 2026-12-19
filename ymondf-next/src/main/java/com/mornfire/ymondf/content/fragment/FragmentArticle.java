package com.mornfire.ymondf.content.fragment;

public record FragmentArticle(int number, String series, String tier, int texture) {

    public static final int TEXTURE_VARIANTS = 66;
    public static final int MIN_NUMBER = 1;
    public static final int MAX_NUMBER = 999;

    public FragmentArticle {
        if (number < MIN_NUMBER || number > MAX_NUMBER) {
            throw new IllegalArgumentException("fragment number out of range: " + number);
        }
    }

    public static int textureFor(int number) {
        return Math.floorMod(number - 1, TEXTURE_VARIANTS) + 1;
    }

    public String titleKey() {
        return "ymondf.fragment." + number + ".title";
    }

    public String bodyKey() {
        return "ymondf.fragment." + number + ".body";
    }

    public String label() {
        return String.format("%03d", number);
    }
}
