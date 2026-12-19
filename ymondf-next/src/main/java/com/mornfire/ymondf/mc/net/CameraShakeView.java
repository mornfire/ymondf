package com.mornfire.ymondf.mc.net;

public interface CameraShakeView {
    void add(float intensity, int ticks);

    final class Holder {
        private static volatile CameraShakeView view;

        public static void set(CameraShakeView value) {
            view = value;
        }

        public static boolean available() {
            return view != null;
        }

        public static void add(float intensity, int ticks) {
            CameraShakeView current = view;
            if (current != null) {
                current.add(intensity, ticks);
            }
        }

        private Holder() {
        }
    }
}
