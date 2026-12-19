package com.mornfire.ymondf.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mornfire.ymondf.core.ModId;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

public final class QuestKeys {
    public static final String CATEGORY = "key.categories.ymondf";
    public static KeyMapping openQuest;

    @EventBusSubscriber(modid = ModId.MOD_ID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Registration {
        @SubscribeEvent
        public static void register(RegisterKeyMappingsEvent event) {
            openQuest = new KeyMapping("key.ymondf.quest", InputConstants.Type.KEYSYM,
                    GLFW.GLFW_KEY_J, CATEGORY);
            event.register(openQuest);
        }

        private Registration() {
        }
    }

    @EventBusSubscriber(modid = ModId.MOD_ID, value = Dist.CLIENT)
    public static final class Ticking {
        @SubscribeEvent
        public static void onClientTick(ClientTickEvent.Post event) {
            if (openQuest == null) {
                return;
            }
            Minecraft minecraft = Minecraft.getInstance();
            while (openQuest.consumeClick()) {
                if (minecraft.screen == null && minecraft.player != null) {
                    minecraft.setScreen(new QuestScreen());
                }
            }
        }

        private Ticking() {
        }
    }

    private QuestKeys() {
    }
}
