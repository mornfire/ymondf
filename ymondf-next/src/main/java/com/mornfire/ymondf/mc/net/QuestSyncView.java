package com.mornfire.ymondf.mc.net;

import java.util.List;

public interface QuestSyncView {
    void update(int stage, int total, String objective, boolean mwChapter,
                List<String> done, List<String> steps);

    final class Holder {
        private static volatile QuestSyncView view;

        public static void set(QuestSyncView value) {
            view = value;
        }

        public static boolean available() {
            return view != null;
        }

        public static void update(int stage, int total, String objective, boolean mwChapter,
                                  List<String> done, List<String> steps) {
            QuestSyncView current = view;
            if (current != null) {
                current.update(stage, total, objective, mwChapter, done, steps);
            }
        }

        private Holder() {
        }
    }
}
