package com.mornfire.ymondf.mc.net;

public interface ScatterTextView {
    void apply(boolean active, String text);

    final class Holder {
        private static volatile ScatterTextView view;

        public static void set(ScatterTextView value) {
            view = value;
        }

        public static boolean available() {
            return view != null;
        }

        public static void apply(boolean active, String text) {
            ScatterTextView current = view;
            if (current != null) {
                current.apply(active, text);
            }
        }

        private Holder() {
        }
    }
}
