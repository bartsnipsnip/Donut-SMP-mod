package com.donutprofit.gui;

import com.donutprofit.config.ModConfig;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.ProfitEntry;
import com.donutprofit.model.ProfitEntry.IngredientLine;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

import java.util.List;

/**
 * Large price breakdown screen opened when clicking any item in OrderProfitScreen.
 * Shows big Craft Cost, Order Payout, Net Profit cards, every ingredient's unit price
 * and subtotal, skipped <1,000 order fallback info, and a persistent Favorite toggle.
 */
public final class RecipeDetailScreen extends Screen {
    private static final int YELLOW_OUTLINE = 0xFFFACC15;
    private static final int ORANGE_OUTLINE = 0xFFF97316;
    private static final int PANEL_BG = 0xEE1F1912;

    private final Screen parent;
    private final ProfitEntry entry;
    private final ModConfig config;
    private final ItemPriceCache cache;

    private ButtonWidget backBtn;
    private ButtonWidget favoriteBtn;

    public RecipeDetailScreen(Screen parent, ProfitEntry entry, ModConfig config, ItemPriceCache cache) {
        super(entry.outputStack().getName());
        this.parent = parent;
        this.entry = entry;
        this.config = config;
        this.cache = cache;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;

        backBtn = ButtonWidget.builder(Text.literal("< Back"), btn -> close())
                .dimensions(left + 8, 13, 52, 18)
                .build();

        favoriteBtn = ButtonWidget.builder(getFavoriteLabel(), btn -> {
            config.toggleFavorite(entry.outputId().toString());
            btn.setMessage(getFavoriteLabel());
        }).dimensions(left + panelWidth - 92, 13, 84, 18).build();

        this.addDrawableChild(backBtn);
        this.addDrawableChild(favoriteBtn);
    }

    private Text getFavoriteLabel() {
        boolean fav = config.isFavorite(entry.outputId().toString());
        return Text.literal(fav ? "★ Favorited" : "☆ Favorite");
    }

    private static void drawRectBorder(DrawContext context, int x, int y, int width, int height, int color) {
        context.fill(x, y, x + width, y + 1, color);
        context.fill(x, y + height - 1, x + width, y + height, color);
        context.fill(x, y, x + 1, y + height, color);
        context.fill(x + width - 1, y, x + width, y + height, color);
    }

    private void drawDoubleBorder(DrawContext context, int x1, int y1, int x2, int y2) {
        drawRectBorder(context, x1, y1, x2 - x1, y2 - y1, YELLOW_OUTLINE);
        drawRectBorder(context, x1 + 1, y1 + 1, (x2 - x1) - 2, (y2 - y1) - 2, ORANGE_OUTLINE);
    }

    private void renderStyledButton(DrawContext context, ButtonWidget button, boolean selected) {
        if (button == null) {
            return;
        }
        int x = button.getX();
        int y = button.getY();
        int w = button.getWidth();
        int h = button.getHeight();
        boolean hovered = button.isHovered();

        int bg = selected ? (hovered ? 0xEE4A3114 : 0xEE38240E) : (hovered ? 0xEE3A2815 : 0xEE221A12);
        int outer = selected ? YELLOW_OUTLINE : (hovered ? 0xFFFEF08A : ORANGE_OUTLINE);
        int inner = selected ? ORANGE_OUTLINE : (hovered ? YELLOW_OUTLINE : 0xFF9A3412);
        int textCol = selected ? 0xFFFDE047 : (hovered ? 0xFFFFFFFF : 0xFFFEF3C7);

        context.fill(x, y, x + w, y + h, bg);
        drawRectBorder(context, x, y, w, h, outer);
        drawRectBorder(context, x + 1, y + 1, w - 2, h - 2, inner);
        context.drawCenteredTextWithShadow(
                this.textRenderer,
                button.getMessage(),
                x + w / 2,
                y + (h - 8) / 2,
                textCol
        );
    }

    private void drawPriceCard(
            DrawContext context,
            int x,
            int y,
            int width,
            int height,
            String label,
            String bigValue,
            String subText,
            int valueColor
    ) {
        context.fill(x, y, x + width, y + height, 0xEE140F0A);
        drawRectBorder(context, x, y, width, height, ORANGE_OUTLINE);
        drawRectBorder(context, x + 1, y + 1, width - 2, height - 2, YELLOW_OUTLINE);

        context.drawCenteredTextWithShadow(this.textRenderer, label, x + width / 2, y + 5, 0xFFFDBA74);

        // Big 1.25x scaled price number (auto-steps down if super long)
        int rawWidth = this.textRenderer.getWidth(bigValue);
        float scale = (rawWidth * 1.25f <= width - 10) ? 1.25f : 1.0f;
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(x + (width - rawWidth * scale) / 2.0f, y + 17);
        matrices.scale(scale, scale);
        context.drawTextWithShadow(this.textRenderer, bigValue, 0, 0, valueColor);
        matrices.popMatrix();

        context.drawCenteredTextWithShadow(this.textRenderer, subText, x + width / 2, y + 32, 0xFFCBD5E1);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        this.renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;
        int top = 6;
        int bottom = this.height - 6;

        context.fill(left, top, left + panelWidth, bottom, PANEL_BG);
        drawDoubleBorder(context, left, top, left + panelWidth, bottom);
        context.fill(left + 2, 40, left + panelWidth - 2, 41, ORANGE_OUTLINE);

        super.render(context, mouseX, mouseY, delta);

        boolean isFav = config.isFavorite(entry.outputId().toString());
        renderStyledButton(context, backBtn, false);
        renderStyledButton(context, favoriteBtn, isFav);

        // Big output item frame + scaled title
        int iconX = left + 66;
        int iconY = 10;
        drawDoubleBorder(context, iconX - 2, iconY - 2, iconX + 22, iconY + 22);
        context.drawItem(entry.outputStack(), iconX + 2, iconY + 2);

        String itemTitle = entry.outputStack().getName().getString()
                + (entry.outputCount() > 1 ? " x" + entry.outputCount() : "");
        int maxTitleW = Math.max(80, (left + panelWidth - 98) - (iconX + 28));
        float titleScale = (this.textRenderer.getWidth(itemTitle) * 1.25f <= maxTitleW) ? 1.25f : 1.0f;
        if (this.textRenderer.getWidth(itemTitle) * titleScale > maxTitleW) {
            itemTitle = this.textRenderer.trimToWidth(itemTitle, (int) (maxTitleW / titleScale) - 6) + "...";
        }
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(iconX + 28, 11);
        matrices.scale(titleScale, titleScale);
        context.drawTextWithShadow(this.textRenderer, itemTitle, 0, 0, 0xFFFEF08A);
        matrices.popMatrix();

        context.drawTextWithShadow(
                this.textRenderer,
                entry.outputId().toString(),
                iconX + 28,
                26,
                0xFFFDBA74
        );

        // 3 Big Price Summary Cards
        int cardGap = 4;
        int cardY = 46;
        int cardH = 44;
        int cardW = (panelWidth - 12 - cardGap * 2) / 3;

        drawPriceCard(
                context,
                left + 6,
                cardY,
                cardW,
                cardH,
                "CRAFT COST",
                NumberFormatUtil.formatMoney(entry.totalCraftCost()),
                "for x" + entry.outputCount() + " crafted",
                0xFFFEF3C7
        );

        drawPriceCard(
                context,
                left + 6 + cardW + cardGap,
                cardY,
                cardW,
                cardH,
                "ORDER PAYOUT",
                NumberFormatUtil.formatMoney(entry.validOrderPayout()),
                NumberFormatUtil.formatInt(entry.validOrderVolume()) + " req" + (entry.usedFallback() ? " *" : ""),
                entry.usedFallback() ? 0xFFFCD34D : 0xFF55FFFF
        );

        double profit = entry.netProfit();
        drawPriceCard(
                context,
                left + 6 + (cardW + cardGap) * 2,
                cardY,
                cardW,
                cardH,
                "NET PROFIT",
                NumberFormatUtil.formatSignedMoney(profit),
                String.format("%s%.1f%% ROI", entry.roiPercent() >= 0 ? "+" : "", entry.roiPercent()),
                profit > 0 ? 0xFF4ADE80 : (profit < 0 ? 0xFFF87171 : 0xFFCBD5E1)
        );

        // All Ingredients Price Breakdown Panel
        boolean hasFallback = entry.usedFallback() && entry.skippedHighestOrder() != null;
        int ingTop = 95;
        int ingBottom = bottom - (hasFallback ? 26 : 16);
        context.fill(left + 6, ingTop, left + panelWidth - 6, ingBottom, 0xEE140F0A);
        drawRectBorder(context, left + 6, ingTop, panelWidth - 12, ingBottom - ingTop, ORANGE_OUTLINE);

        int colNameX = left + 30;
        int colEachX = left + panelWidth - 152;
        int colTotalX = left + panelWidth - 78;

        // Ingredient header bar
        context.fill(left + 7, ingTop + 1, left + panelWidth - 7, ingTop + 14, 0xEE221A12);
        context.drawTextWithShadow(
                this.textRenderer,
                "ALL INGREDIENTS (" + entry.allIngredients().size() + ")",
                left + 12,
                ingTop + 4,
                0xFFFDE047
        );
        context.drawTextWithShadow(this.textRenderer, "Each", colEachX, ingTop + 4, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Total", colTotalX, ingTop + 4, 0xFFFDE047);

        List<IngredientLine> ingredients = entry.allIngredients();
        int rowsTop = ingTop + 16;
        int availableH = Math.max(20, ingBottom - rowsTop - 2);
        int rowH = Math.min(24, Math.max(16, availableH / Math.max(1, ingredients.size())));

        for (int i = 0; i < ingredients.size(); i++) {
            int ry = rowsTop + i * rowH;
            if (ry + rowH > ingBottom) {
                break;
            }
            IngredientLine ing = ingredients.get(i);
            int rowBg = i % 2 == 0 ? 0xCC1C1611 : 0xCC17120D;
            context.fill(left + 8, ry, left + panelWidth - 8, ry + rowH - 1, rowBg);

            int textY = ry + (rowH - 8) / 2;
            context.drawItem(ing.stack(), left + 10, ry + Math.max(0, (rowH - 16) / 2));

            String nameStr = ing.count() + "x " + ing.stack().getName().getString();
            int maxNameW = Math.max(40, colEachX - colNameX - 6);
            if (this.textRenderer.getWidth(nameStr) > maxNameW) {
                nameStr = this.textRenderer.trimToWidth(nameStr, maxNameW - 6) + "...";
            }
            context.drawTextWithShadow(this.textRenderer, nameStr, colNameX, textY, 0xFFF1F5F9);

            context.drawTextWithShadow(
                    this.textRenderer,
                    NumberFormatUtil.formatMoney(ing.unitCost()),
                    colEachX,
                    textY,
                    0xFFFDBA74
            );
            context.drawTextWithShadow(
                    this.textRenderer,
                    NumberFormatUtil.formatMoney(ing.subtotal()),
                    colTotalX,
                    textY,
                    0xFFFEF08A
            );
        }

        if (hasFallback) {
            String fb = "Fallback: skipped " + entry.skippedSmallOrders()
                    + " order(s) < " + NumberFormatUtil.formatInt(config.minOrderVolume)
                    + " (high was " + NumberFormatUtil.formatMoney(entry.skippedHighestOrder().pricePerItem())
                    + " x" + NumberFormatUtil.formatInt(entry.skippedHighestOrder().remainingAmount()) + ")";
            context.drawCenteredTextWithShadow(this.textRenderer, fb, this.width / 2, bottom - 21, 0xFFFACC15);
        }

        String footer = "ESC or Back to return · Click Favorite to pin to Favorites tab";
        context.drawCenteredTextWithShadow(this.textRenderer, footer, this.width / 2, bottom - 11, 0xFFFDBA74);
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
