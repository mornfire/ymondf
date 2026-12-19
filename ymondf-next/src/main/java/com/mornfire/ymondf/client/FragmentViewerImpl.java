package com.mornfire.ymondf.client;

import com.mornfire.ymondf.mc.net.FragmentViewer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

public final class FragmentViewerImpl implements FragmentViewer {
    @Override
    public void open(int number, int texture, Component title, Component body, boolean fromDossier,
                     String tapeVoice, float tapeSeconds, String tapeLabel) {
        Minecraft.getInstance().setScreen(
                new FragmentScreen(number, texture, title, body, fromDossier, tapeVoice,
                        tapeSeconds, tapeLabel));
    }
}
