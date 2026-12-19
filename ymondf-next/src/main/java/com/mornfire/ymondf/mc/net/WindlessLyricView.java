package com.mornfire.ymondf.mc.net;

public interface WindlessLyricView {
    void show(int line, int holdTicks);

    final class Holder {
        private static volatile WindlessLyricView view;

        public static void set(WindlessLyricView value) {
            view = value;
        }

        public static boolean available() {
            return view != null;
        }

        public static void show(int line, int holdTicks) {
            WindlessLyricView current = view;
            if (current != null) {
                current.show(line, holdTicks);
            }
        }

        private Holder() {
        }
    }
}
