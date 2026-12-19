package com.mornfire.gmld.quest.client;

import com.mornfire.gmld.Gmld;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

@EventBusSubscriber(modid = Gmld.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class QuestKeyMappings {
    public static final KeyMapping OPEN_QUESTS = new KeyMapping(
            "key.gmld.quests",
            InputConstants.Type.KEYSYM,
            InputConstants.KEY_J,
            "key.categories.gmld");

    @SubscribeEvent
    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.register(OPEN_QUESTS);
    }

    private QuestKeyMappings() {}
}
