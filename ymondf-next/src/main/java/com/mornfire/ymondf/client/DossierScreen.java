package com.mornfire.ymondf.client;

import com.mornfire.ymondf.core.ModId;
import com.mornfire.ymondf.mc.net.ConfirmPayload;
import com.mornfire.ymondf.mc.net.FragmentRequestPayload;
import com.mornfire.ymondf.mc.net.PageSeenPayload;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public class DossierScreen extends Screen {
    private static final ResourceLocation PAPER =
            ResourceLocation.fromNamespaceAndPath(ModId.MOD_ID, "textures/gui/paper.png");
    private static final float A4 = 1.4142F;
    private static final int MAX_PANEL_HEIGHT = 380;
    private static final int LINE_HEIGHT = 10;
    private static final float OPEN_VEIL = 0.92F;
    private static final int OPEN_FADE_MS = 300;

    private final List<Component> pages;
    private final List<Integer> collected;
    private final boolean canConfirm;
    private final List<List<FormattedCharSequence>> sheets = new ArrayList<>();
    private final List<Integer> sheetPage = new ArrayList<>();

    private final List<Integer> sheetColor = new ArrayList<>();

    private int page;
    private int tocScroll;
    private int lastReportedPage = -1;
    private long openStartMs = -1L;

    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int tocLeft;
    private int tocTop;
    private int tocWidth;
    private int tocHeight;
    private int textLeft;
    private int textTop;
    private int textWidth;
    private int maxLines;
    private int hintTop;
    private int footerTop;

    public DossierScreen(List<Component> pages, List<Integer> collected, boolean canConfirm) {
        super(Component.literal("YMONDF-01"));
        this.pages = pages;
        this.collected = collected;
        this.canConfirm = canConfirm;
    }

    @Override
    protected void init() {
        super.init();
        if (this.openStartMs < 0L) {
            this.openStartMs = Util.getMillis();
        }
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

        int margin = Math.max(8, panelW / 18);
        this.tocLeft = this.panelLeft + margin;
        this.tocWidth = Math.max(34, panelW / 5);
        this.tocTop = this.panelTop + margin;
        this.tocHeight = panelH - margin * 2;
        this.textLeft = this.tocLeft + this.tocWidth + 5;
        this.textTop = this.panelTop + margin;
        this.textWidth = this.panelLeft + panelW - margin - this.textLeft;
        this.maxLines = Math.max(4, (panelH - margin * 2 - 28) / LINE_HEIGHT);
        this.hintTop = this.textTop + this.maxLines * LINE_HEIGHT;
        this.footerTop = this.hintTop + LINE_HEIGHT + 2;

        Font font = Minecraft.getInstance().font;
        this.sheets.clear();
        this.sheetPage.clear();
        this.sheetColor.clear();
        for (int index = 0; index < this.pages.size(); index++) {
            int fallback = pageColor(this.pages.get(index));
            List<FormattedCharSequence> lines = font.split(this.pages.get(index), this.textWidth);
            if (lines.isEmpty()) {
                this.sheets.add(List.of());
                this.sheetPage.add(index);
                this.sheetColor.add(fallback);
                continue;
            }
            for (int start = 0; start < lines.size(); start += this.maxLines) {
                this.sheets.add(List.copyOf(lines.subList(start,
                        Math.min(start + this.maxLines, lines.size()))));
                this.sheetPage.add(index);
                this.sheetColor.add(fallback);
            }
        }
        this.page = Math.min(this.page, Math.max(this.sheets.size() - 1, 0));
        clampScroll();
        reportCurrentPage();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        drawPaper(graphics);
        drawToc(graphics, mouseX, mouseY);
        drawText(graphics);
        drawConfirm(graphics, mouseX, mouseY);
        drawFooter(graphics);
        drawOpenFade(graphics);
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

    private int visibleTocRows() {
        return Math.max(1, this.tocHeight / LINE_HEIGHT - 1);
    }

    private void clampScroll() {
        int max = Math.max(0, this.collected.size() - visibleTocRows());
        this.tocScroll = Math.max(0, Math.min(this.tocScroll, max));
    }

    private void drawToc(GuiGraphics graphics, int mouseX, int mouseY) {
        int margin = Math.max(8, this.panelWidth / 18);
        int separator = this.tocLeft + this.tocWidth;
        graphics.fill(separator, this.panelTop + margin, separator + 1,
                this.panelTop + this.panelHeight - margin, ClientBootstrap.SEPARATOR);

        Font font = Minecraft.getInstance().font;
        FormattedCharSequence header = Component.literal(Integer.toString(this.collected.size()))
                .getVisualOrderText();
        graphics.drawString(font, header, this.tocLeft, this.tocTop, ClientBootstrap.LABEL, false);

        int rows = visibleTocRows();
        for (int row = 0; row < rows; row++) {
            int index = this.tocScroll + row;
            if (index >= this.collected.size()) {
                break;
            }
            int y = this.tocTop + (row + 1) * LINE_HEIGHT;
            int number = this.collected.get(index);
            boolean hovered = mouseX >= this.tocLeft && mouseX < this.tocLeft + this.tocWidth
                    && mouseY >= y && mouseY < y + LINE_HEIGHT;
            if (hovered) {
                graphics.fill(this.tocLeft - 1, y - 1, this.tocLeft + this.tocWidth,
                        y + LINE_HEIGHT - 1, ClientBootstrap.SHADE);
            }
            FormattedCharSequence label = Component.literal(String.format("%03d", number))
                    .getVisualOrderText();
            graphics.drawString(font, label, this.tocLeft + 2, y,
                    hovered ? ClientBootstrap.TITLE : ClientBootstrap.LABEL, false);
        }
    }

    private void drawText(GuiGraphics graphics) {
        if (this.sheets.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        int y = this.textTop;
        int fallback = this.sheetColor.get(this.page);
        for (FormattedCharSequence line : this.sheets.get(this.page)) {

            graphics.drawString(font, line, this.textLeft, y, fallback, false);
            y += LINE_HEIGHT;
        }
    }

    private static int pageColor(Component page) {
        int[] found = {-1};
        page.visit((style, text) -> {
            if (found[0] < 0 && style.getColor() != null) {
                found[0] = style.getColor().getValue();
            }
            return java.util.Optional.empty();
        }, Style.EMPTY);
        return found[0] < 0 ? ClientBootstrap.BODY : found[0];
    }

    private void drawConfirm(GuiGraphics graphics, int mouseX, int mouseY) {
        if (!this.canConfirm) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        FormattedCharSequence hint = Component.translatable("ymondf.dossier.confirm")
                .getVisualOrderText();
        boolean hovered = mouseX >= this.textLeft && mouseX < this.textLeft + this.textWidth
                && mouseY >= this.hintTop && mouseY < this.hintTop + LINE_HEIGHT;
        int x = this.textLeft + (this.textWidth - font.width(hint)) / 2;
        graphics.drawString(font, hint, x, this.hintTop,
                hovered ? ClientBootstrap.TITLE : ClientBootstrap.LABEL, false);
        graphics.fill(x, this.hintTop + LINE_HEIGHT - 1, x + font.width(hint),
                this.hintTop + LINE_HEIGHT,
                hovered ? ClientBootstrap.TITLE : ClientBootstrap.RULE);
    }

    private void drawFooter(GuiGraphics graphics) {
        if (this.sheets.isEmpty()) {
            return;
        }
        Font font = Minecraft.getInstance().font;
        if (this.page > 0) {
            graphics.drawString(font, Component.literal("\u25c0"), this.textLeft, this.footerTop,
                    ClientBootstrap.LABEL, false);
        }
        if (this.page < this.sheets.size() - 1) {
            graphics.drawString(font, Component.literal("\u25b6"),
                    this.textLeft + this.textWidth - 6, this.footerTop,
                    ClientBootstrap.LABEL, false);
        }
        FormattedCharSequence indicator = Component.literal(
                (this.page + 1) + " / " + this.sheets.size()).getVisualOrderText();
        graphics.drawString(font, indicator,
                this.textLeft + (this.textWidth - font.width(indicator)) / 2, this.footerTop,
                ClientBootstrap.LABEL, false);
    }

    private void drawOpenFade(GuiGraphics graphics) {
        float progress = Mth.clamp((Util.getMillis() - this.openStartMs) / (float) OPEN_FADE_MS,
                0.0F, 1.0F);
        if (progress >= 1.0F) {
            return;
        }
        int alpha = Math.round((1.0F - progress) * OPEN_VEIL * 255.0F);
        if (alpha > 0) {
            graphics.fill(0, 0, this.width, this.height, alpha << 24);
        }
    }

    private int currentLogicalPage() {
        if (this.sheets.isEmpty()) {
            return -1;
        }
        return this.sheetPage.get(this.page);
    }

    private void reportCurrentPage() {
        int logical = currentLogicalPage();
        if (logical < 0 || logical == this.lastReportedPage) {
            return;
        }
        this.lastReportedPage = logical;
        PacketDistributor.sendToServer(new PageSeenPayload(logical));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int number = tocNumberAt(mouseX, mouseY);
            if (number > 0) {
                PacketDistributor.sendToServer(new FragmentRequestPayload(number));
                turnPage();
                return true;
            }
            if (this.canConfirm && mouseY >= this.hintTop && mouseY < this.hintTop + LINE_HEIGHT) {
                PacketDistributor.sendToServer(ConfirmPayload.INSTANCE);
                turnPage();
                return true;
            }
            if (mouseY >= this.footerTop - 2 && mouseY < this.footerTop + 8) {
                if (mouseX < this.textLeft + this.textWidth / 2) {
                    pageBack();
                } else {
                    pageForward();
                }
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    private int tocNumberAt(double mouseX, double mouseY) {
        if (mouseX < this.tocLeft || mouseX >= this.tocLeft + this.tocWidth) {
            return 0;
        }
        int row = (int) ((mouseY - this.tocTop) / LINE_HEIGHT) - 1;
        if (row < 0 || row >= visibleTocRows()) {
            return 0;
        }
        int index = this.tocScroll + row;
        return index < this.collected.size() ? this.collected.get(index) : 0;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (mouseX >= this.tocLeft && mouseX < this.tocLeft + this.tocWidth) {
            if (scrollY > 0.0D) {
                this.tocScroll--;
                clampScroll();
                return true;
            }
            if (scrollY < 0.0D) {
                this.tocScroll++;
                clampScroll();
                return true;
            }
            return true;
        }
        if (scrollY > 0.0D) {
            pageBack();
            return true;
        }
        if (scrollY < 0.0D) {
            pageForward();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_LEFT) {
            pageBack();
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT) {
            pageForward();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    private void pageBack() {
        if (this.page > 0) {
            this.page--;
            turnPage();
        }
    }

    private void pageForward() {
        if (this.page < this.sheets.size() - 1) {
            this.page++;
            turnPage();
        }
    }

    private void turnPage() {
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F));
        reportCurrentPage();
    }
}
