package com.mornfire.ymondf.mc.net;

import java.util.List;
import net.minecraft.network.chat.Component;

public interface DossierViewer {
    void open(List<Component> pages, List<Integer> collected, boolean canConfirm);

    final class Holder {
        private static volatile DossierViewer viewer;

        public static void set(DossierViewer value) {
            viewer = value;
        }

        public static boolean available() {
            return viewer != null;
        }

        public static void open(List<Component> pages, List<Integer> collected, boolean canConfirm) {
            DossierViewer current = viewer;
            if (current != null) {
                current.open(pages, collected, canConfirm);
            }
        }

        private Holder() {
        }
    }
}
