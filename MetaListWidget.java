package com.donutprofit.gui;

import com.donutprofit.meta.MetaRow;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.AlwaysSelectedEntryListWidget;
import net.minecraft.text.Text;

import java.util.List;

public final class MetaListWidget extends AlwaysSelectedEntryListWidget<MetaListWidget.Row> {
    private static final int ROW_HEIGHT = 28;
    private final int leftX;

    public MetaListWidget(MinecraftClient client, int width, int height, int y, int leftX) {
        super(client, width, height, y, ROW_HEIGHT);
        this.leftX = leftX;
        this.setX(leftX);
    }

    public void setRows(List<MetaRow> rows) {
        this.clearEntries();
        this.setSelected(null);
        for (int i = 0; i < rows.size(); i++) {
            this.addEntry(new Row(rows.get(i), i));
        }
        this.setScrollY(0);
    }

    public MetaRow consumeSelectedRow() {
        Row selected = this.getSelectedOrNull();
        if (selected != null) {
            this.setSelected(null);
            return selected.data;
        }
        return null;
    }

    public boolean isEmpty() {
        return this.children().isEmpty();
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
        final MetaRow data;
        final int rowIndex;

        Row(MetaRow data, int rowIndex) {
            this.data = data;
            this.rowIndex = rowIndex;
        }

        @Override
        public void render(DrawContext context, int mouseX, int mouseY, boolean hovered, float deltaTicks) {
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

            int profitX = baseLeft + entryWidth - 54;
            int payoutX = profitX - 54;
            int costX = payoutX - 52;
            int infoX = baseLeft + 132;

            context.drawItem(data.outputStack(), baseLeft + 4, y + 5);

            String title = data.title();
            int maxTitleW = Math.max(40, (infoX - (baseLeft + 24)) - 4);
            if (tr.getWidth(title) > maxTitleW) {
                title = tr.trimToWidth(title, maxTitleW - 6) + "...";
            }
            context.drawTextWithShadow(tr, title, baseLeft + 23, y + 4, data.highlightPurple() ? 0xFFE879F9 : 0xFFF1F5F9);

            String sub = data.subtitle();
            if (tr.getWidth(sub) > maxTitleW) {
                sub = tr.trimToWidth(sub, maxTitleW - 6) + "...";
            }
            context.drawTextWithShadow(tr, sub, baseLeft + 23, y + 14, 0xFFFDBA74);

            int maxInfoW = Math.max(40, costX - infoX - 6);
            String info = data.infoText();
            if (tr.getWidth(info) > maxInfoW) {
                info = tr.trimToWidth(info, maxInfoW - 6) + "...";
            }
            context.drawTextWithShadow(tr, info, infoX, y + 9, 0xFFCBD5E1);

            if (data.hasAllPrices()) {
                context.drawTextWithShadow(tr, NumberFormatUtil.formatMoneyCompact(data.cost()), costX, y + 9, 0xFFE2E8F0);
                context.drawTextWithShadow(tr, NumberFormatUtil.formatMoneyCompact(data.payout()), payoutX, y + 9, 0xFF55FFFF);
                int pColor = data.profit() > 0 ? 0xFF4ADE80 : (data.profit() < 0 ? 0xFFF87171 : 0xFF94A3B8);
                context.drawTextWithShadow(tr, NumberFormatUtil.formatSignedCompact(data.profit()), profitX, y + 9, pColor);
            } else {
                context.drawTextWithShadow(tr, "—", costX, y + 9, 0xFF64748B);
                context.drawTextWithShadow(tr, data.payout() > 0 ? NumberFormatUtil.formatMoneyCompact(data.payout()) : "—", payoutX, y + 9, 0xFF64748B);
                context.drawTextWithShadow(tr, "No Data", profitX, y + 9, 0xFF9CA3AF);
            }
        }

        @Override
        public Text getNarration() {
            return Text.literal(data.title());
        }
    }
}
