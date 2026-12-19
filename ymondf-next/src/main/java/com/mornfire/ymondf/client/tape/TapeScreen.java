package com.mornfire.ymondf.client.tape;

import com.mornfire.ymondf.mc.net.TapeVolumePayload;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import org.lwjgl.glfw.GLFW;

public final class TapeScreen extends Screen {

    private static final int ROW_HEIGHT = 22;
    private static final int VISIBLE_ROWS = 11;

    private final List<String> volumeIds;
    private final List<Component> volumeTitles;
    private final List<Integer> volumeCounts;

    private final Map<Integer, Line> lines = new HashMap<>();
    private int volume = -1;
    private int total;
    private int scroll;
    private int selected;
    private int requestedOffset = -1;
    private boolean auto = true;
    private boolean wasPlaying;
    private boolean pendingPlay;
    private int volumeScroll;
    private String status = "";

    private record Line(String id, String voice, Component speaker, Component text,
                        float seconds) {
    }

    public TapeScreen(List<String> volumeIds, List<Component> volumeTitles,
                      List<Integer> volumeCounts) {
        super(Component.translatable("ymondf.tape.screen.title"));
        this.volumeIds = volumeIds;
        this.volumeTitles = volumeTitles;
        this.volumeCounts = volumeCounts;
    }

    @Override
    protected void init() {
        if (volume < 0 && !volumeIds.isEmpty()) {
            requestVolume(0);
        }
    }

    private void requestVolume(int index) {
        TapePlayer.stop();
        wasPlaying = false;
        pendingPlay = false;
        status = "";
        volume = index;
        if (index >= 0 && index < volumeIds.size()) {
            InterludeMusic.play(volumeIds.get(index));
        } else {
            InterludeMusic.stop();
        }
        scroll = 0;
        selected = 0;
        total = index < volumeCounts.size() ? volumeCounts.get(index) : 0;
        lines.clear();
        requestedOffset = -1;
        requestChunk(0);
    }

    private void requestChunk(int offset) {
        if (volume < 0 || offset == requestedOffset) {
            return;
        }
        requestedOffset = offset;
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.getConnection() != null) {
            minecraft.getConnection().send(new com.mornfire.ymondf.mc.net.TapeRequestPayload(
                    volume, offset));
        }
    }

    public void acceptVolume(TapeVolumePayload payload) {
        if (payload.volume() != volume) {
            return;
        }
        total = payload.total();
        for (int index = 0; index < payload.ids().size(); index++) {
            lines.put(payload.offset() + index, new Line(payload.ids().get(index),
                    payload.voices().get(index), payload.speakers().get(index),
                    payload.texts().get(index), payload.seconds().get(index)));
        }
        if (pendingPlay && lines.containsKey(selected)) {
            playSelected();
        }
    }

    private void playSelected() {
        Line line = lines.get(selected);
        if (line == null) {
            TapePlayer.stop();
            wasPlaying = false;
            pendingPlay = true;
            requestChunk(Math.max(0, selected - 1));
            status = Component.translatable("ymondf.tape.screen.loading").getString();
            return;
        }
        pendingPlay = false;
        TapePlayer.play(line.voice(), line.seconds());
        wasPlaying = TapePlayer.playing();
        status = line.speaker().getString() + " · " + line.text().getString();
    }

    private void move(int delta) {
        if (total <= 0) {
            return;
        }
        selected = Math.max(0, Math.min(total - 1, selected + delta));
        if (selected < scroll) {
            scroll = selected;
        } else if (selected >= scroll + VISIBLE_ROWS) {
            scroll = selected - VISIBLE_ROWS + 1;
        }
        if (!lines.containsKey(selected) || scroll < requestedOffset
                || scroll + VISIBLE_ROWS > requestedOffset + TapeVolumePayload.WINDOW) {
            requestChunk(Math.max(0, selected - VISIBLE_ROWS / 2));
        }
        playSelected();
    }

    @Override
    public void tick() {
        if (wasPlaying && !TapePlayer.playing()) {
            wasPlaying = false;
            if (auto) {
                if (selected < total - 1) {
                    move(1);
                } else if (volume + 1 < volumeIds.size()) {
                    requestVolume(volume + 1);
                    pendingPlay = true;
                    status = Component.translatable("ymondf.tape.screen.loading").getString();
                }
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 262;
        int top = this.height / 2 - 132;
        graphics.fill(left, top, left + 524, top + 264, 0xEE15110D);

        graphics.drawString(font, Component.translatable("ymondf.tape.screen.title"), left + 12,
                top + 8, 0xFFE8D9A8, false);
        graphics.drawString(font, auto
                        ? Component.translatable("ymondf.tape.screen.auto_on")
                        : Component.translatable("ymondf.tape.screen.auto_off"),
                left + 360, top + 8, 0xFF9A8E74, false);

        for (int index = 0; index < volumeIds.size() && index < 15; index++) {
            int row = index - volumeScroll;
            if (row < 0 || row >= 13) {
                continue;
            }
            int y = top + 28 + row * 18;
            boolean current = index == volume;
            int color = current ? 0xFFFFE49B : 0xFFB8A98C;
            Component title = index < volumeTitles.size() ? volumeTitles.get(index)
                    : Component.literal(volumeIds.get(index));
            graphics.drawString(font, trim(title.getString(), 20), left + 12, y, color, false);
            String count = "(" + (index < volumeCounts.size() ? volumeCounts.get(index) : 0) + ")";
            graphics.drawString(font, count, left + 196 - font.width(count), y, 0xFF7D7261,
                    false);
        }

        int listLeft = left + 214;
        int listRight = left + 512;
        graphics.fill(listLeft - 6, top + 22, listRight, top + 24, 0xFF4A3B28);

        for (int row = 0; row < VISIBLE_ROWS; row++) {
            int index = scroll + row;
            if (index >= total) {
                break;
            }
            int y = top + 30 + row * ROW_HEIGHT;
            boolean current = index == selected;
            if (current) {
                graphics.fill(listLeft - 4, y - 3, listRight - 4, y + 19, 0x55352A18);
            }
            Line line = lines.get(index);
            if (line == null) {
                graphics.drawString(font, "...", listLeft, y, 0xFF6E6352, false);
                continue;
            }
            graphics.drawString(font, line.speaker().getString(), listLeft, y, 0xFFD7B96B,
                    false);
            List<FormattedCharSequence> wrapped = font.split(line.text(), listRight - listLeft - 64);
            if (!wrapped.isEmpty()) {
                graphics.drawString(font, wrapped.get(0), listLeft + 58, y, 0xFFE9E1D0, false);
            }
        }

        String hint = Component.translatable("ymondf.tape.screen.hint").getString();
        graphics.drawString(font, hint, left + 12, top + 246, 0xFF8F836C, false);
        if (!status.isEmpty()) {
            graphics.drawString(font, trim(status, 120), left + 12, top + 228, 0xFFC9BFA9,
                    false);
        } else if (volume >= 0) {
            String position = (selected + 1) + "/" + total;
            graphics.drawString(font, position, left + 500 - font.width(position), top + 246,
                    0xFF8F836C, false);
        }
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static String trim(String text, int max) {
        return text.length() <= max ? text : text.substring(0, max - 1) + "…";
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int left = this.width / 2 - 262;
        int top = this.height / 2 - 132;

        if (button == 0 && mouseX >= left + 8 && mouseX <= left + 200 && mouseY >= top + 24
                && mouseY <= top + 264) {
            int row = (int) ((mouseY - top - 28) / 18) + volumeScroll;
            if (row >= 0 && row < volumeIds.size() && row != volume) {
                requestVolume(row);
                return true;
            }
            return true;
        }

        if (button == 0 && mouseX >= left + 208 && mouseX <= left + 512 && mouseY >= top + 28
                && mouseY <= top + 28 + VISIBLE_ROWS * ROW_HEIGHT) {
            int row = (int) ((mouseY - top - 28) / ROW_HEIGHT);
            int index = scroll + row;
            if (index >= 0 && index < total) {
                selected = index;
                playSelected();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (volumeIds.size() > 13 && mouseX < this.width / 2 - 55) {
            volumeScroll = (int) Math.max(0, Math.min(volumeIds.size() - 13,
                    volumeScroll - Math.signum(scrollY)));
            return true;
        }
        scroll = (int) Math.max(0, Math.min(Math.max(0, total - VISIBLE_ROWS),
                scroll - Math.signum(scrollY)));
        requestChunk(scroll);
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        switch (keyCode) {
            case GLFW.GLFW_KEY_SPACE -> {
                if (TapePlayer.playing()) {
                    TapePlayer.stop();
                    wasPlaying = false;
                    status = Component.translatable("ymondf.tape.screen.paused").getString();
                } else {
                    playSelected();
                }
                return true;
            }
            case GLFW.GLFW_KEY_DOWN, GLFW.GLFW_KEY_J -> {
                move(1);
                return true;
            }
            case GLFW.GLFW_KEY_UP, GLFW.GLFW_KEY_K -> {
                move(-1);
                return true;
            }
            case GLFW.GLFW_KEY_A -> {
                auto = !auto;
                return true;
            }
            default -> {
                return super.keyPressed(keyCode, scanCode, modifiers);
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void onClose() {
        TapePlayer.stop();
        InterludeMusic.stop();
        super.onClose();
    }
}
