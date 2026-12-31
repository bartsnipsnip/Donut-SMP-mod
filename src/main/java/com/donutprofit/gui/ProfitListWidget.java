package com.donutprofit.gui;

import com.donutprofit.model.ProfitEntry;
import com.donutprofit.model.ProfitEntry.IngredientLine;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class ProfitListWidget extends AlwaysSelectedEntryListWidget<ProfitListWidget.Row> {
    private static final int ROW_HEIGHT = 28;
    private final int leftX;

    public ProfitListWidget(MinecraftClient client, int width, int height, int y, int leftX) {
        super(client, width, height, y, ROW_HEIGHT);
        this.leftX = leftX;
        this.setX(leftX);
    }

    public void setEntries(List<ProfitEntry> entries) {
        this.clearEntries();
        for (ProfitEntry entry : entries) {
            this.addEntry(new Row(entry, leftX));
        }
        this.setScrollY(0);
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

    public final class Row extends AlwaysSelectedEntryListWidget.Entry<Row> {
        final ProfitEntry entry;
        final int baseLeft;

        Row(ProfitEntry entry, int baseLeft) {
            this.entry = entry;
            this.baseLeft = baseLeft;
        }

        @Override
        public void render(
                DrawContext context,
                int index,
                int y,
                int x,
                int entryWidth,
                int entryHeight,
                int mouseX,
                int mouseY,
                boolean hovered,
                float tickDelta
        ) {
            TextRenderer tr = client.textRenderer;
            int bg = hovered ? 0xDD362717 : (index % 2 == 0 ? 0xCC1C1611 : 0xCC17120D);
            context.fill(baseLeft, y, baseLeft + entryWidth, y + entryHeight - 2, bg);
            if (hovered) {
                context.drawBorder(baseLeft, y, entryWidth, entryHeight - 2, 0xFFFACC15);
                context.drawBorder(baseLeft + 1, y + 1, entryWidth - 2, entryHeight - 4, 0xFFF97316);
            } else {
                context.fill(baseLeft, y + entryHeight - 3, baseLeft + entryWidth, y + entryHeight - 2, 0x88F97316);
            }

            int textY = y + 8;

            // 1. Output item icon + name + craft count
            context.drawItem(entry.outputStack(), baseLeft + 6, y + 5);
            String label = entry.outputStack().getName().getString();
            if (entry.outputCount() > 1) {
                label += " x" + entry.outputCount();
            }
            if (tr.getWidth(label) > 130) {
                label = tr.trimToWidth(label, 124) + "...";
            }
            context.drawTextWithShadow(tr, label, baseLeft + 26, textY, 0xFFF1F5F9);

            // 2. Up to 2 main crafting ingredients next to output item
            int ingX = baseLeft + 166;
            List<IngredientLine> main = entry.mainIngredients();
            for (int i = 0; i < Math.min(2, main.size()); i++) {
                IngredientLine ing = main.get(i);
                int slotX = ingX + i * 88;
                context.drawItem(ing.stack(), slotX, y + 5);
                String qtyText = "x" + ing.count();
                context.drawTextWithShadow(tr, qtyText, slotX + 20, textY, 0xFFCBD5E1);
            }

            // 3. Total craft cost
            String costText = NumberFormatUtil.formatMoneyCompact(entry.totalCraftCost());
            context.drawTextWithShadow(tr, costText, baseLeft + 356, textY, 0xFFE2E8F0);

            // 4. Valid order payout price (+ amber fallback marker if a <1,000 order was skipped)
            String payoutText = NumberFormatUtil.formatMoneyCompact(entry.validOrderPayout());
            if (entry.usedFallback()) {
                payoutText += " *";
            }
            context.drawTextWithShadow(
                    tr,
                    payoutText,
                    baseLeft + 444,
                    textY,
                    entry.usedFallback() ? 0xFFFCD34D : 0xFF93C5FD
            );

            // 5. Net profit (explicit +/- sign + semantic color)
            double profit = entry.netProfit();
            String profitText = NumberFormatUtil.formatSignedCompact(profit);
            int profitColor = profit > 0 ? 0xFF4ADE80 : (profit < 0 ? 0xFFF87171 : 0xFF94A3B8);
            context.drawTextWithShadow(tr, profitText, baseLeft + 558, textY, profitColor);
        }

        @Override
        public Text getNarration() {
            return Text.literal(entry.outputStack().getName().getString()
                    + " profit " + NumberFormatUtil.formatSignedMoney(entry.netProfit()));
        }
    }
}
