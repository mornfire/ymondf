package com.mornfire.ymondf.client.tape;

import com.mornfire.ymondf.mc.net.TapeViewer;
import net.minecraft.client.Minecraft;

public final class TapeViewerImpl implements TapeViewer {
    private static TapeScreen last;

    @Override
    public void openList(java.util.List<String> ids, java.util.List<net.minecraft.network.chat.Component> titles,
                         java.util.List<Integer> counts) {
        last = new TapeScreen(ids, titles, counts);
        Minecraft.getInstance().setScreen(last);
    }

    @Override
    public void showVolume(com.mornfire.ymondf.mc.net.TapeVolumePayload payload) {
        if (last != null) {
            last.acceptVolume(payload);
        }
    }

    static TapeScreen last() {
        return last;
    }
}
