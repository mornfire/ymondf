package com.mornfire.gmld.dialogue.client;

import com.mornfire.gmld.Gmld;
import com.mornfire.gmld.client.ClientInputLock;
import com.mornfire.gmld.dialogue.Dialogues;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Gmld.MOD_ID, value = Dist.CLIENT)
public final class DialogueClientEvents {
    @SubscribeEvent
    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ClientDialogues.close();
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (ClientDialogues.lockMovement()) {
            ClientInputLock.clear(event.getInput());
        }
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientDialogues.tick();
    }

    @SubscribeEvent
    public static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAboveAll(
                ResourceLocation.fromNamespaceAndPath(Gmld.MOD_ID, "dialogue_overlay"),
                DialogueOverlay::render);
    }

    @SubscribeEvent
    public static void onKey(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS) {
            return;
        }
        DialoguePanel panel = ClientDialogues.panel();
        if (panel == null) {
            return;
        }
        if (event.getKey() == GLFW.GLFW_KEY_ESCAPE) {
            ClientDialogues.select(Dialogues.CLOSE_INDEX);
            ClientDialogues.close();
            return;
        }
        if (isAdvanceKey(event.getKey())) {
            if (panel.isTyping()) {
                panel.revealAll();
                return;
            }
            PacketDistributor.sendToServer(new com.mornfire.gmld.dialogue.net.DialogueAdvancePayload());
            return;
        }
        int index = event.getKey() - GLFW.GLFW_KEY_1;
        if (index >= 0 && index < panel.options().size()) {
            ClientDialogues.select(index);
        }
    }

    private static boolean isAdvanceKey(int keyCode) {
        return keyCode == GLFW.GLFW_KEY_SPACE
                || keyCode == GLFW.GLFW_KEY_ENTER
                || keyCode == GLFW.GLFW_KEY_KP_ENTER;
    }

    @SubscribeEvent
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        DialoguePanel panel = ClientDialogues.panel();
        if (panel == null) {
            return;
        }
        if (panel.isTyping()) {
            panel.revealAll();
            event.setCanceled(true);
            return;
        }
        PacketDistributor.sendToServer(new com.mornfire.gmld.dialogue.net.DialogueAdvancePayload());
        event.setCanceled(true);
    }

    private DialogueClientEvents() {}
}
