package com.donutprofit.gui;

import com.donutprofit.model.ProfitEntry;
import com.donutprofit.model.ProfitEntry.IngredientLine;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.text.Text;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class ProfitListWidget extends AlwaysSelectedEntryListWidget<ProfitListWidget.Row> {
    private static final int ROW_HEIGHT = 28;
    private final int leftX;
    private Set<String> favoriteIds = Set.of();

    public ProfitListWidget(MinecraftClient client, int width, int height, int y, int leftX) {
        super(client, width, height, y, ROW_HEIGHT);
        this.leftX = leftX;
        this.setX(leftX);
    }

    public void setFavorites(List<String> ids) {
        this.favoriteIds = ids == null ? Set.of() : new HashSet<>(ids);
    }

    public void setEntries(List<ProfitEntry> entries) {
        this.clearEntries();
        this.setSelected(null);
        for (int i = 0; i < entries.size(); i++) {
            this.addEntry(new Row(entries.get(i), i));
        }
        this.setScrollY(0);
    }

    /** Returns the clicked row entry once and clears selection so clicking opens the detail screen. */
    public ProfitEntry consumeSelectedEntry() {
        Row selected = this.getSelectedOrNull();
        if (selected != null) {
            this.setSelected(null);
            return selected.entry;
        }
        return null;
    }

    public boolean isEmpty() {
        return this.children().isEmpty();
    }

    public ProfitEntry getHoveredEntry(double mouseX, double mouseY) {
        Row row = this.getEntryAtPosition(mouseX, mouseY);
        return row != null ? row.entry : null;
    }

    @Override
    public int getRowWidth() {
        return this.width - 12;
    }

    @Override
    protected int getScrollbarX() {
        return this.leftX + this.width - 6;
    }

    private static void drawRectBorder(DrawContext context, int x, int y, int width, int height, int color) {
        context.fill(x, y, x + width, y + 1, color);
        context.fill(x, y + height - 1, x + width, y + height, color);
        context.fill(x, y, x + 1, y + height, color);
        context.fill(x + width - 1, y, x + width, y + height, color);
    }

    public final class Row extends AlwaysSelectedEntryListWidget.Entry<Row> {
        final ProfitEntry entry;
        final int rowIndex;

        Row(ProfitEntry entry, int rowIndex) {
            this.entry = entry;
            this.rowIndex = rowIndex;
        }

        @Override
        public void render(
                DrawContext context,
                int mouseX,
                int mouseY,
                boolean hovered,
                float deltaTicks
        ) {
            TextRenderer tr = client.textRenderer;
            int baseLeft = this.getContentX();
            int y = this.getContentY();
            int entryWidth = this.getContentWidth();
            int entryHeight = this.getContentHeight();

            int bg = hovered ? 0xDD362717 : (rowIndex % 2 == 0 ? 0xCC1C1611 : 0xCC17120D);
            context.fill(baseLeft, y, baseLeft + entryWidth, y + entryHeight - 2, bg);
            if (hovered) {
                drawRectBorder(context, baseLeft, y, entryWidth, entryHeight - 2, 0xFFFACC15);
                drawRectBorder(context, baseLeft + 1, y + 1, entryWidth - 2, entryHeight - 4, 0xFFF97316);
            } else {
                context.fill(baseLeft, y + entryHeight - 3, baseLeft + entryWidth, y + entryHeight - 2, 0x88F97316);
            }

            int textY = y + 9;

            // Compute responsive column anchors matching OrderProfitScreen header
            int profitX = baseLeft + entryWidth - 52;
            int payoutX = profitX - 54;
            int costX = payoutX - 52;
            int ingX = baseLeft + 112;
            int ingAreaWidth = Math.max(80, costX - ingX - 6);

            // 1. Output item icon + name + craft count (+ gold star if favorited)
            boolean isFav = favoriteIds.contains(entry.outputId().toString());
            context.drawItem(entry.outputStack(), baseLeft + 4, y + 5);
            String label = (isFav ? "★ " : "") + entry.outputStack().getName().getString();
            if (entry.outputCount() > 1) {
                label += " x" + entry.outputCount();
            }
            int maxLabelWidth = Math.max(40, (ingX - (baseLeft + 22)) - 4);
            if (tr.getWidth(label) > maxLabelWidth) {
                label = tr.trimToWidth(label, maxLabelWidth - 6) + "...";
            }
            context.drawTextWithShadow(tr, label, baseLeft + 22, textY, isFav ? 0xFFFDE047 : 0xFFF1F5F9);

            // 2. ALL crafting ingredients (no limit — dynamically spaced to fit up to 9 distinct items)
            List<IngredientLine> ingredients = entry.allIngredients();
            int totalIng = ingredients.size();
            boolean compactLabels = totalIng > 4 || (totalIng * 38) > ingAreaWidth;
            int slotStep = compactLabels
                    ? Math.max(18, ingAreaWidth / Math.max(1, totalIng))
                    : 38;

            for (int i = 0; i < totalIng; i++) {
                IngredientLine ing = ingredients.get(i);
                int slotX = ingX + i * slotStep;
                if (compactLabels) {
                    context.drawItem(ing.stack(), slotX, y + 1);
                    String qtyText = String.valueOf(ing.count());
                    int tx = slotX + Math.max(0, (16 - tr.getWidth(qtyText)) / 2);
                    context.drawTextWithShadow(tr, qtyText, tx, y + 17, 0xFFCBD5E1);
                } else {
                    context.drawItem(ing.stack(), slotX, y + 5);
                    String qtyText = "x" + ing.count();
                    context.drawTextWithShadow(tr, qtyText, slotX + 17, textY, 0xFFCBD5E1);
                }
            }

            // 3. Total craft cost
            String costText = NumberFormatUtil.formatMoneyCompact(entry.totalCraftCost());
            context.drawTextWithShadow(tr, costText, costX, textY, 0xFFE2E8F0);

            // 4. Valid order payout price (+ amber fallback marker if a <1,000 order was skipped)
            String payoutText = NumberFormatUtil.formatMoneyCompact(entry.validOrderPayout());
            if (entry.usedFallback()) {
                payoutText += " *";
            }
            context.drawTextWithShadow(
                    tr,
                    payoutText,
                    payoutX,
                    textY,
                    entry.usedFallback() ? 0xFFFCD34D : 0xFF93C5FD
            );

            // 5. Net profit (explicit +/- sign + semantic color)
            double profit = entry.netProfit();
            String profitText = NumberFormatUtil.formatSignedCompact(profit);
            int profitColor = profit > 0 ? 0xFF4ADE80 : (profit < 0 ? 0xFFF87171 : 0xFF94A3B8);
            context.drawTextWithShadow(tr, profitText, profitX, textY, profitColor);
        }

        @Override
        public Text getNarration() {
            return Text.literal(entry.outputStack().getName().getString()
                    + " profit " + NumberFormatUtil.formatSignedMoney(entry.netProfit()));
        }
    }
}
