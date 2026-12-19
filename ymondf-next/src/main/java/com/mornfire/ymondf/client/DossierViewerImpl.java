package com.mornfire.ymondf.client;

import com.mornfire.ymondf.mc.net.DossierViewer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class DossierViewerImpl implements DossierViewer {
    private static DossierScreen last;

    @Override
    public void open(List<Component> pages, List<Integer> collected, boolean canConfirm) {
        last = new DossierScreen(pages, collected, canConfirm);
        Minecraft.getInstance().setScreen(last);
    }

    static DossierScreen last() {
        return last;
    }
}
