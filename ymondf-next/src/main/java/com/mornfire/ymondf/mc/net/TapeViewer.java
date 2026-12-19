package com.mornfire.ymondf.mc.net;

import java.util.List;
import net.minecraft.network.chat.Component;

public interface TapeViewer {
    void openList(List<String> ids, List<Component> titles, List<Integer> counts);

    void showVolume(TapeVolumePayload payload);

    final class Holder {
        private static volatile TapeViewer viewer;

        public static void set(TapeViewer value) {
            viewer = value;
        }

        public static boolean available() {
            return viewer != null;
        }

        public static void openList(List<String> ids, List<Component> titles,
                                    List<Integer> counts) {
            TapeViewer current = viewer;
            if (current != null) {
                current.openList(ids, titles, counts);
            }
        }

        public static void showVolume(TapeVolumePayload payload) {
            TapeViewer current = viewer;
            if (current != null) {
                current.showVolume(payload);
            }
        }

        private Holder() {
        }
    }
}
