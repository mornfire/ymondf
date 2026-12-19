package com.mornfire.ymondf.mc.net;

public interface ScreenFadeView {
    void apply(float target, int ticks, int color);

    final class Holder {
        private static volatile ScreenFadeView view;

        public static void set(ScreenFadeView value) {
            view = value;
        }

        public static boolean available() {
            return view != null;
        }

        public static void apply(float target, int ticks, int color) {
            ScreenFadeView current = view;
            if (current != null) {
                current.apply(target, ticks, color);
            }
        }

        private Holder() {
        }
    }
}
