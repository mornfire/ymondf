package com.mornfire.ymondf.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;

public final class QuestScreen extends Screen {
    private static final int PANEL_WIDTH = 260;
    private static final int PANEL_HEIGHT = 196;
    private static final int ROW_HEIGHT = 12;
    private static final int NEAR = 3;

    private int scroll;

    public QuestScreen() {
        super(Component.translatable("ymondf.quest.screen.title"));
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        drawRoundedRect(graphics, x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 0xF012121E);
        drawGradientBorder(graphics, x, y, x + PANEL_WIDTH, y + PANEL_HEIGHT, 240);

        graphics.drawCenteredString(this.font, this.title, x + PANEL_WIDTH / 2, y + 10, 0xFFFFFFFF);
        graphics.drawCenteredString(this.font, progressText(), x + PANEL_WIDTH / 2, y + 24,
                0xFFFFD9A0);

        int barWidth = PANEL_WIDTH - 32;
        int barY = y + 36;
        float fraction = QuestState.total() > 0
                ? (float) QuestState.stage() / QuestState.total() : 0.0F;
        graphics.fill(x + 16, barY, x + 16 + barWidth, barY + 4, 0xFF252530);
        int fillWidth = (int) (barWidth * Mth.clamp(fraction, 0.0F, 1.0F));
        if (fillWidth > 0) {
            graphics.fillGradient(x + 16, barY, x + 16 + fillWidth, barY + 4,
                    0xFF60A0FF, 0xFFB0D0FF);
        }

        drawObjective(graphics, x, y + 48);

        List<String> steps = QuestState.steps();
        if (steps.isEmpty()) {
            graphics.drawCenteredString(this.font, Component.translatable("ymondf.quest.all_done"),
                    x + PANEL_WIDTH / 2, y + 84, 0xFF9CFFB0);
            return;
        }

        int listTop = y + 78;
        int bottom = y + PANEL_HEIGHT - 14;
        clampScroll(listTop, bottom);
        for (int row = 0; row < visibleRows(listTop, bottom); row++) {
            int index = this.scroll + row;
            if (index >= steps.size()) {
                break;
            }
            String stepId = steps.get(index);
            boolean done = QuestState.isDone(stepId);
            boolean current = index == QuestState.stage();
            boolean near = Math.abs(index - QuestState.stage()) <= NEAR;
            int rowY = listTop + row * ROW_HEIGHT;

            if (!done && !current && !near) {
                graphics.drawString(this.font, "???", x + 26, rowY, 0xFF555566, false);
                continue;
            }

            int dotColor = done ? 0xFF60E080 : current ? 0xFFFFD9A0 : 0xFF505070;
            graphics.fill(x + 16, rowY + 2, x + 20, rowY + 6, dotColor);
            if (current) {
                graphics.drawString(this.font, "\u25b6", x + 9, rowY, 0xFFFFD9A0, false);
            }
            int textColor = done ? 0xFF9CFFB0 : current ? 0xFFFFFFFF : 0xFF707090;
            Component label = Component.translatable(QuestState.titleKey(stepId));
            graphics.drawString(this.font, label, x + 26, rowY, textColor, false);
            if (done) {
                graphics.drawString(this.font, "\u2713", x + PANEL_WIDTH - 22, rowY,
                        0xFF60E080, false);
            }
        }
    }

    private void drawObjective(GuiGraphics graphics, int x, int y) {
        String key = QuestState.stage() >= QuestState.total()
                ? "ymondf.quest.all_done" : QuestState.objective();
        if (key.isEmpty()) {
            return;
        }
        Component text = key.indexOf('.') >= 0
                ? Component.translatable(key) : Component.literal(key);
        int drawn = 0;
        for (FormattedCharSequence line : this.font.split(text, PANEL_WIDTH - 32)) {
            if (drawn >= 2) {
                break;
            }
            graphics.drawString(this.font, line, x + 16, y + drawn * 10,
                    0xFFB9C4D8, false);
            drawn++;
        }
    }

    private String progressText() {
        return QuestState.stage() + " / " + QuestState.total();
    }

    private int visibleRows(int top, int bottom) {
        return Math.max(1, (bottom - top) / ROW_HEIGHT);
    }

    private void clampScroll(int top, int bottom) {
        int max = Math.max(0, QuestState.steps().size() - visibleRows(top, bottom));
        this.scroll = Math.max(0, Math.min(this.scroll, max));
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0.0D) {
            this.scroll--;
        } else if (scrollY < 0.0D) {
            this.scroll++;
        }
        int x = (this.width - PANEL_WIDTH) / 2;
        int y = (this.height - PANEL_HEIGHT) / 2;
        clampScroll(y + 78, y + PANEL_HEIGHT - 14);
        return true;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static void drawRoundedRect(GuiGraphics graphics, int x1, int y1, int x2, int y2,
                                        int color) {
        graphics.fill(x1 + 2, y1, x2 - 2, y2, color);
        graphics.fill(x1, y1 + 2, x2, y2 - 2, color);
        graphics.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, color);
    }

    private static void drawGradientBorder(GuiGraphics graphics, int x1, int y1, int x2, int y2,
                                           int alpha) {
        int top = (alpha << 24) | 0x4A4A68;
        int bottom = (alpha << 24) | 0x2A2A40;
        graphics.fillGradient(x1 + 2, y1, x2 - 2, y1 + 1, top, bottom);
        graphics.fillGradient(x1 + 2, y2 - 1, x2 - 2, y2, bottom, top);
        graphics.fill(x1, y1 + 2, x1 + 1, y2 - 2, top);
        graphics.fill(x2 - 1, y1 + 2, x2, y2 - 2, top);
    }
}
