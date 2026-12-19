package com.mornfire.ymondf.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

public final class QuestHud {
    private static final int X = 8;
    private static final int Y = 8;
    private static final int LINE_HEIGHT = 12;

    private static final int HIT_WIDTH = 200;

    private static boolean installed;
    private static boolean collapsed;

    private static String cachedKey = "";
    private static String cachedLanguage = "";
    private static FormattedCharSequence cachedObjective;
    private static String cachedProgress = "";
    private static int cachedStage = -1;
    private static int cachedTotal = -1;

    public static void install() {
        if (installed) {
            return;
        }
        installed = true;
        NeoForge.EVENT_BUS.addListener(QuestHud::onMouse);
        NeoForge.EVENT_BUS.addListener(QuestHud::onLoggingOut);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        collapsed = false;
    }

    private static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != GLFW.GLFW_PRESS || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null || !QuestState.active()) {
            return;
        }
        double scaleX = minecraft.getWindow().getGuiScaledWidth()
                / (double) minecraft.getWindow().getScreenWidth();
        double scaleY = minecraft.getWindow().getGuiScaledHeight()
                / (double) minecraft.getWindow().getScreenHeight();
        double mouseX = minecraft.mouseHandler.xpos() * scaleX;
        double mouseY = minecraft.mouseHandler.ypos() * scaleY;
        int height = collapsed ? LINE_HEIGHT : LINE_HEIGHT * 2;
        if (mouseX >= X - 2 && mouseX <= X + HIT_WIDTH
                && mouseY >= Y - 2 && mouseY <= Y + height + 2) {
            collapsed = !collapsed;
            event.setCanceled(true);
        }
    }

    public static void render(GuiGraphics graphics) {
        if (!QuestState.active()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || minecraft.player == null) {
            return;
        }
        Font font = minecraft.font;
        boolean finished = QuestState.stage() >= QuestState.total();
        if (!collapsed) {
            String key = finished || QuestState.objective().isEmpty()
                    ? "ymondf.quest.all_done" : QuestState.objective();
            String language = minecraft.getLanguageManager().getSelected();
            if (!key.equals(cachedKey) || !language.equals(cachedLanguage)) {
                cachedKey = key;
                cachedLanguage = language;
                Component text = key.indexOf('.') >= 0
                        ? Component.translatable(key) : Component.literal(key);
                cachedObjective = text.getVisualOrderText();
            }
            int color = finished ? 0xFF9CFFB0 : 0xFFE0E0F0;
            graphics.drawString(font, cachedObjective, X, Y, color, true);
        }

        int stage = QuestState.stage();
        int total = QuestState.total();
        if (stage != cachedStage || total != cachedTotal) {
            cachedStage = stage;
            cachedTotal = total;
            cachedProgress = stage + "/" + total;
        }
        int progressY = collapsed ? Y : Y + LINE_HEIGHT;
        graphics.drawString(font, cachedProgress, X, progressY, 0xFFFFD9A0, true);

        if (collapsed) {
            graphics.drawString(font, "\u203a", X + font.width(cachedProgress) + 4, progressY,
                    0xFF8A8A9A, false);
        }
    }

    private QuestHud() {
    }
}
