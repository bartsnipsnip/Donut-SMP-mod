package com.donutprofit.gui;

import com.donutprofit.meta.MetaRow;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

public final class MetaDetailScreen extends Screen {
    private static final int YELLOW_OUTLINE = 0xFFFACC15;
    private static final int ORANGE_OUTLINE = 0xFFF97316;
    private static final int PANEL_BG = 0xEE1F1912;

    private final Screen parent;
    private final MetaRow row;
    private ButtonWidget backBtn;

    public MetaDetailScreen(Screen parent, MetaRow row) {
        super(Text.literal(row.title()));
        this.parent = parent;
        this.row = row;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;
        backBtn = ButtonWidget.builder(Text.literal("< Back"), btn -> close())
                .dimensions(left + 8, 13, 52, 18)
                .build();
        this.addDrawableChild(backBtn);
    }

    private static void drawRectBorder(DrawContext context, int x, int y, int width, int height, int color) {
        context.fill(x, y, x + width, y + 1, color);
        context.fill(x, y + height - 1, x + width, y + height, color);
        context.fill(x, y, x + 1, y + height, color);
        context.fill(x + width - 1, y, x + width, y + height, color);
    }

    private void drawCard(DrawContext context, int x, int y, int w, int h, String label, String value, int valueColor) {
        context.fill(x, y, x + w, y + h, 0xEE140F0A);
        drawRectBorder(context, x, y, w, h, ORANGE_OUTLINE);
        drawRectBorder(context, x + 1, y + 1, w - 2, h - 2, YELLOW_OUTLINE);
        context.drawCenteredTextWithShadow(this.textRenderer, label, x + w / 2, y + 6, 0xFFFDBA74);
        int rawW = this.textRenderer.getWidth(value);
        float scale = (rawW * 1.25f <= w - 10) ? 1.25f : 1.0f;
        Matrix3x2fStack m = context.getMatrices();
        m.pushMatrix();
        m.translate(x + (w - rawW * scale) / 2.0f, y + 20);
        m.scale(scale, scale);
        context.drawTextWithShadow(this.textRenderer, value, 0, 0, valueColor);
        m.popMatrix();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);
        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;
        int top = 6;
        int bottom = this.height - 6;

        context.fill(left, top, left + panelWidth, bottom, PANEL_BG);
        drawRectBorder(context, left, top, panelWidth, bottom - top, YELLOW_OUTLINE);
        drawRectBorder(context, left + 1, top + 1, panelWidth - 2, bottom - top - 2, ORANGE_OUTLINE);
        context.fill(left + 2, 40, left + panelWidth - 2, 41, ORANGE_OUTLINE);

        super.render(context, mouseX, mouseY, delta);

        // Styled Back button
        int bx = backBtn.getX(), by = backBtn.getY(), bw = backBtn.getWidth(), bh = backBtn.getHeight();
        context.fill(bx, by, bx + bw, by + bh, backBtn.isHovered() ? 0xEE3A2815 : 0xEE221A12);
        drawRectBorder(context, bx, by, bw, bh, backBtn.isHovered() ? 0xFFFEF08A : ORANGE_OUTLINE);
        context.drawCenteredTextWithShadow(this.textRenderer, backBtn.getMessage(), bx + bw / 2, by + 5, 0xFFFEF3C7);

        // Title + Icon
        int iconX = left + 66;
        drawRectBorder(context, iconX - 2, 9, 24, 24, YELLOW_OUTLINE);
        context.drawItem(row.outputStack(), iconX + 2, 13);
        context.drawTextWithShadow(this.textRenderer, row.title(), iconX + 28, 12, row.highlightPurple() ? 0xFFE879F9 : 0xFFFEF08A);
        context.drawTextWithShadow(this.textRenderer, row.subtitle(), iconX + 28, 25, 0xFFFDBA74);

        // 3 Big Price Cards
        int gap = 4;
        int cardW = (panelWidth - 12 - gap * 2) / 3;
        drawCard(context, left + 6, 47, cardW, 42, "TOTAL COST", row.hasAllPrices() ? NumberFormatUtil.formatMoney(row.cost()) : "—", 0xFFFEF3C7);
        drawCard(context, left + 6 + cardW + gap, 47, cardW, 42, "ORDER PAYOUT", row.payout() > 0 ? NumberFormatUtil.formatMoney(row.payout()) : "—", 0xFF55FFFF);
        int pCol = row.profit() > 0 ? 0xFF4ADE80 : (row.profit() < 0 ? 0xFFF87171 : 0xFFCBD5E1);
        drawCard(context, left + 6 + (cardW + gap) * 2, 47, cardW, 42, "NET PROFIT", row.hasAllPrices() ? NumberFormatUtil.formatSignedMoney(row.profit()) : "No Data", pCol);

        // Details Box
        int boxTop = 96;
        int boxBottom = bottom - 18;
        context.fill(left + 6, boxTop, left + panelWidth - 6, boxBottom, 0xEE140F0A);
        drawRectBorder(context, left + 6, boxTop, panelWidth - 12, boxBottom - boxTop, ORANGE_OUTLINE);
        context.drawTextWithShadow(this.textRenderer, "BREAKDOWN", left + 12, boxTop + 6, 0xFFFDE047);

        int dy = boxTop + 20;
        for (String line : row.detailLines()) {
            if (dy + 12 > boxBottom) break;
            context.drawTextWithShadow(this.textRenderer, line, left + 12, dy, 0xFFFEF3C7);
            dy += 13;
        }

        context.drawCenteredTextWithShadow(this.textRenderer, "ESC or Back to return", this.width / 2, bottom - 12, 0xFFFDBA74);
    }

    @Override
    public void close() {
        if (this.client != null) {
            this.client.setScreen(parent);
        }
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
