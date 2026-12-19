package com.mornfire.ymondf.client;

import com.mornfire.ymondf.client.tape.TapePlayer;
import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;
import org.lwjgl.glfw.GLFW;

public class FragmentScreen extends Screen {
    private static final ResourceLocation PAPER =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/gui/paper.png");
    private static final float A4 = 1.4142F;
    private static final int MAX_PANEL_HEIGHT = 330;
    private static final int LINE_HEIGHT = 10;
    private static final int ICON_MIN = 28;
    private static final int ICON_MAX = 44;
    private static final int ICON_GAP = 8;
    private static final int FOOTER_GAP = 14;

    private final int number;
    private final int texture;
    private final Component title;
    private final Component body;
    private final boolean fromDossier;
    private final String tapeVoice;
    private final float tapeSeconds;
    private final String tapeLabel;
    private final List<List<FormattedCharSequence>> sheets = new ArrayList<>();
    private final ItemStack icon = new ItemStack(ModItems.FRAGMENT.get());

    private int page;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int textLeft;
    private int textTop;
    private int textWidth;
    private int iconLeft;
    private int iconTop;
    private int iconSize;
    private int footerTop;

    public FragmentScreen(int number, int texture, Component title, Component body,
                          boolean fromDossier, String tapeVoice, float tapeSeconds,
                          String tapeLabel) {
        super(Component.literal(String.format("%03d", number)));
        this.number = number;
        this.texture = texture;
        this.title = title;
        this.body = body;
        this.fromDossier = fromDossier;
        this.tapeVoice = tapeVoice == null ? "" : tapeVoice;
        this.tapeSeconds = tapeSeconds;
        this.tapeLabel = tapeLabel == null ? "" : tapeLabel;
    }

    @Override
    protected void init() {
        super.init();
        int panelH = Math.min(this.height - 16, MAX_PANEL_HEIGHT);
        int panelW = Math.round(panelH / A4);
        if (panelW > this.width - 16) {
            panelW = this.width - 16;
            panelH = Math.round(panelW * A4);
        }
        this.panelWidth = panelW;
        this.panelHeight = panelH;
        this.panelLeft = (this.width - panelW) / 2;
        this.panelTop = (this.height - panelH) / 2;

        Font font = Minecraft.getInstance().font;
        int margin = Math.max(10, panelW / 16);
        this.textLeft = this.panelLeft + margin;
        this.textWidth = panelW - margin * 2;
        this.iconSize = Mth.clamp(panelH / 7, ICON_MIN, ICON_MAX);
        this.iconLeft = this.panelLeft + panelW - margin - this.iconSize;
        this.iconTop = this.panelTop + margin;
        this.textTop = this.iconTop + this.iconSize + ICON_GAP;

        int bottom = this.panelTop + panelH - margin;
        int lines = Math.max(3, (bottom - FOOTER_GAP - this.textTop) / LINE_HEIGHT);
        this.footerTop = Math.min(this.textTop + lines * LINE_HEIGHT + 3, bottom - LINE_HEIGHT);

        this.icon.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(this.texture));

        List<Component> content = new ArrayList<>();
        content.add(this.title);
        content.add(this.body);
        this.sheets.clear();
        for (Component part : content) {
            List<FormattedCharSequence> split = font.split(part, this.textWidth);
            for (int start = 0; start < split.size(); start += lines) {
                this.sheets.add(List.copyOf(split.subList(start,
                        Math.min(start + lines, split.size()))));
            }
        }
        this.page = Math.min(this.page, Math.max(this.sheets.size() - 1, 0));
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        drawPaper(graphics);

        float scale = this.iconSize / 16.0F;
        graphics.pose().pushPose();
        graphics.pose().translate(this.iconLeft, this.iconTop, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.renderItem(this.icon, 0, 0);
        graphics.pose().popPose();

        graphics.fill(this.textLeft, this.textTop - 4, this.textLeft + this.textWidth,
                this.textTop - 3, ClientBootstrap.SEPARATOR);

        Font font = Minecraft.getInstance().font;
        if (!this.sheets.isEmpty()) {
            int y = this.textTop;
            boolean leading = this.page == 0;
            for (FormattedCharSequence line : this.sheets.get(this.page)) {
                graphics.drawString(font, line, this.textLeft, y,
                        leading ? ClientBootstrap.TITLE : ClientBootstrap.BODY, false);
                y += LINE_HEIGHT;
                leading = false;
            }
        }

        FormattedCharSequence label = Component.literal(String.format("%03d", this.number))
                .getVisualOrderText();
        graphics.drawString(font, label, this.textLeft, this.footerTop,
                ClientBootstrap.LABEL, false);
        if (!this.tapeVoice.isEmpty() && !this.tapeLabel.isEmpty()) {
            FormattedCharSequence tape = Component.translatable("ymondf.fragment.tape",
                    this.tapeLabel).getVisualOrderText();
            graphics.drawString(font, tape, this.textLeft + 40, this.footerTop,
                    ClientBootstrap.LABEL, false);
        }
        if (this.sheets.size() > 1) {
            FormattedCharSequence indicator = Component.literal(
                    (this.page + 1) + " / " + this.sheets.size()).getVisualOrderText();
            graphics.drawString(font, indicator,
                    this.textLeft + this.textWidth - font.width(indicator), this.footerTop,
                    ClientBootstrap.LABEL, false);
        }
        if (this.fromDossier && this.tapeVoice.isEmpty()) {
            FormattedCharSequence back = Component.translatable("ymondf.dossier.back")
                    .getVisualOrderText();
            graphics.drawString(font, back,
                    this.textLeft + (this.textWidth - font.width(back)) / 2, this.footerTop,
                    ClientBootstrap.LABEL, false);
        }
    }

    private void drawPaper(GuiGraphics graphics) {
        int right = this.panelLeft + this.panelWidth;
        int bottom = this.panelTop + this.panelHeight;
        for (int y = this.panelTop; y < bottom; y += 256) {
            for (int x = this.panelLeft; x < right; x += 256) {
                graphics.blit(PAPER, x, y, 0, 0,
                        Math.min(256, right - x), Math.min(256, bottom - y));
            }
        }
        graphics.fill(this.panelLeft, this.panelTop, right, this.panelTop + 1,
                ClientBootstrap.PAPER_EDGE);
        graphics.fill(this.panelLeft, bottom - 1, right, bottom, ClientBootstrap.PAPER_EDGE);
        graphics.fill(this.panelLeft, this.panelTop, this.panelLeft + 1, bottom,
                ClientBootstrap.PAPER_EDGE);
        graphics.fill(right - 1, this.panelTop, right, bottom, ClientBootstrap.PAPER_EDGE);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseY >= this.footerTop - 2 && mouseY < this.footerTop + 10) {
            boolean left = mouseX < this.textLeft + this.textWidth / 2;
            if (left && this.page > 0) {
                this.page--;
                turnPage();
                return true;
            }
            if (!left && this.page < this.sheets.size() - 1) {
                this.page++;
                turnPage();
                return true;
            }
            if (this.fromDossier) {
                backToDossier();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY > 0.0D) {
            if (this.page > 0) {
                this.page--;
                turnPage();
            } else if (this.fromDossier) {
                backToDossier();
            }
            return true;
        }
        if (scrollY < 0.0D) {
            if (this.page < this.sheets.size() - 1) {
                this.page++;
                turnPage();
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_T && !this.tapeVoice.isEmpty()) {
            if (TapePlayer.playing()) {
                TapePlayer.stop();
            } else {
                TapePlayer.play(this.tapeVoice, this.tapeSeconds);
            }
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_LEFT && this.page > 0) {
            this.page--;
            turnPage();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT && this.page < this.sheets.size() - 1) {
            this.page++;
            turnPage();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && this.fromDossier) {
            backToDossier();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void onClose() {
        TapePlayer.stop();
        super.onClose();
    }

    private void backToDossier() {
        DossierScreen dossier = DossierViewerImpl.last();
        Minecraft.getInstance().setScreen(dossier);
    }

    private void turnPage() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
    }
}
