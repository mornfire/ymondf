package com.mornfire.ymondf.mc.net;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public interface DossierService {

    void markPageSeen(ServerPlayer player, int pageIndex);

    View confirm(ServerPlayer player, BlockPos pos);

    record View(List<Component> pages, List<Integer> collected, boolean canConfirm) {
        public View {
            pages = List.copyOf(pages);
            collected = List.copyOf(collected);
        }
    }

    final class Holder {
        private static volatile DossierService service;

        public static void set(DossierService value) {
            service = value;
        }

        public static boolean available() {
            return service != null;
        }

        public static void markPageSeen(ServerPlayer player, int pageIndex) {
            DossierService current = service;
            if (current != null) {
                current.markPageSeen(player, pageIndex);
            }
        }

        public static View confirm(ServerPlayer player, BlockPos pos) {
            DossierService current = service;
            return current == null ? null : current.confirm(player, pos);
        }

        private Holder() {
        }
    }
}
