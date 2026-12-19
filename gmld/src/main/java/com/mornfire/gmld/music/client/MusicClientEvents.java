package com.mornfire.gmld.music.client;

import com.mornfire.gmld.Gmld;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

@EventBusSubscriber(modid = Gmld.MOD_ID, value = Dist.CLIENT)
public final class MusicClientEvents {
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientMusic.stop();
    }

    private MusicClientEvents() {}
}
