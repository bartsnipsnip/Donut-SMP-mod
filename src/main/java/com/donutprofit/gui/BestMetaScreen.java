package com.donutprofit.gui;

import com.donutprofit.api.DonutAuctionOrdersClient;
import com.donutprofit.config.ModConfig;
import com.donutprofit.meta.BonemealData;
import com.donutprofit.meta.MetaIcons;
import com.donutprofit.meta.MetaRow;
import com.donutprofit.meta.MetaTab;
import com.donutprofit.meta.SmeltingData;
import com.donutprofit.meta.VillagerTradeData;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.ProfitEntry;
import com.donutprofit.recipe.RecipeCostResolver;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Main GUI for BartSnipSnip's Ultimate Donut SMP Metas (Minecraft 1.21.11).
 * 4 Main Tabs: Crafter Calculator, Villagers (with 1x Cured switch), Smelting (Charcoal 1=8), Bonemeal Farms.
 */
public final class OrderProfitScreen extends Screen {
    public enum Tab {
        CRAFTING_PROFIT,
        TOP_PROFIT,
        FAVORITES
    }

    private static final int YELLOW_OUTLINE = 0xFFFACC15;
    private static final int ORANGE_OUTLINE = 0xFFF97316;
    private static final int PANEL_BG = 0xEE1F1912;

    private final Screen parent;
    private final ModConfig config;
    private final ItemPriceCache cache;

    private MetaTab mainTab = MetaTab.CRAFTER;
    private Tab activeTab = Tab.TOP_PROFIT;
    private boolean villagerCured = false;
    private boolean villagerBooksOnly = false;
    private BonemealData.Source bonemealSource = BonemealData.Source.BONE_MEAL;
    private String searchQuery = "";
    private long lastCacheVersion = -1L;

    private List<ProfitEntry> allEntries = List.of();
    private List<MetaRow> allMetaRows = List.of();

    // Main 4 Meta Tab buttons
    private ButtonWidget bestMetaBtn;
    private ButtonWidget metaCrafterBtn;
    private ButtonWidget metaVillagersBtn;
    private ButtonWidget metaSmeltingBtn;
    private ButtonWidget metaBonemealBtn;

    // Crafter sub-tab buttons
    private ButtonWidget craftingTabBtn;
    private ButtonWidget topTabBtn;
    private ButtonWidget favoritesTabBtn;

    // Villager toggle buttons
    private ButtonWidget curedToggleBtn;
    private ButtonWidget booksOnlyBtn;

    // Bonemeal source cycle button
    private ButtonWidget bonemealSourceBtn;

    // Shared controls
    private ButtonWidget profitableOnlyBtn;
    private ButtonWidget syncOrdersBtn;
    private ButtonWidget clearCacheBtn;
    private TextFieldWidget searchField;

    private ProfitListWidget listWidget;
    private MetaListWidget metaListWidget;

    public OrderProfitScreen(Screen parent, ModConfig config, ItemPriceCache cache) {
        super(Text.literal("BartSnipSnip's Ultimate Donut SMP Metas"));
        this.parent = parent;
        this.config = config;
        this.cache = cache;
    }

    @Override
    protected void init() {
        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;

        // Top 4 Main Meta Tabs
        int tabGap = 3;
        int tabW = (panelWidth - 12 - tabGap * 4) / 5;
        metaCrafterBtn = ButtonWidget.builder(Text.literal("Crafter"), b -> switchMainTab(MetaTab.CRAFTER))
                .dimensions(left + 6, 41, tabW, 16).build();
        metaVillagersBtn = ButtonWidget.builder(Text.literal("Villagers"), b -> switchMainTab(MetaTab.VILLAGERS))
                .dimensions(left + 6 + (tabW + tabGap), 41, tabW, 16).build();
        metaSmeltingBtn = ButtonWidget.builder(Text.literal("Smelting"), b -> switchMainTab(MetaTab.SMELTING))
                .dimensions(left + 6 + (tabW + tabGap) * 2, 41, tabW, 16).build();
        metaBonemealBtn = ButtonWidget.builder(Text.literal("Bonemeal"), b -> switchMainTab(MetaTab.BONEMEAL))
                .dimensions(left + 6 + (tabW + tabGap) * 3, 41, tabW, 16).build();

        bestMetaBtn = ButtonWidget.builder(Text.literal("Best Meta"), b -> {
            if (this.client != null) this.client.setScreen(new BestMetaScreen(this, config, cache));
        }).dimensions(left + 6 + (tabW + tabGap) * 4, 41, tabW, 16).build();

        // Contextual Row (Crafter sub-tabs OR Villager Cured/Books switches OR Bonemeal source)
        craftingTabBtn = ButtonWidget.builder(Text.literal("All"), btn -> {
            activeTab = Tab.CRAFTING_PROFIT;
            rebuildActiveList();
        }).dimensions(left + 6, 60, 44, 16).build();

        topTabBtn = ButtonWidget.builder(Text.literal("Top Profit"), btn -> {
            activeTab = Tab.TOP_PROFIT;
            rebuildActiveList();
        }).dimensions(left + 53, 60, 66, 16).build();

        favoritesTabBtn = ButtonWidget.builder(getFavoritesLabel(), btn -> {
            activeTab = Tab.FAVORITES;
            rebuildActiveList();
        }).dimensions(left + 122, 60, 74, 16).build();

        curedToggleBtn = ButtonWidget.builder(getCuredLabel(), btn -> {
            villagerCured = !villagerCured;
            btn.setMessage(getCuredLabel());
            refreshData(true);
        }).dimensions(left + 6, 60, 92, 16).build();

        booksOnlyBtn = ButtonWidget.builder(getBooksLabel(), btn -> {
            villagerBooksOnly = !villagerBooksOnly;
            btn.setMessage(getBooksLabel());
            refreshData(true);
        }).dimensions(left + 101, 60, 86, 16).build();

        bonemealSourceBtn = ButtonWidget.builder(getBonemealSourceLabel(), btn -> {
            bonemealSource = bonemealSource.next();
            btn.setMessage(getBonemealSourceLabel());
            refreshData(true);
        }).dimensions(left + 6, 60, 152, 16).build();

        profitableOnlyBtn = ButtonWidget.builder(getProfitableLabel(), btn -> {
            config.profitableOnly = !config.profitableOnly;
            config.save();
            btn.setMessage(getProfitableLabel());
            rebuildActiveList();
        }).dimensions(left + panelWidth - 102, 60, 96, 16).build();

        // Search + Sync + Clear row
        searchField = new TextFieldWidget(
                this.textRenderer,
                left + 6,
                80,
                Math.max(80, panelWidth - 150),
                15,
                Text.literal("Search...")
        );
        searchField.setPlaceholder(Text.literal("Search item, book, or farm..."));
        searchField.setText(searchQuery);
        searchField.setChangedListener(value -> {
            searchQuery = value;
            rebuildActiveList();
        });

        syncOrdersBtn = ButtonWidget.builder(Text.literal("Sync Orders"), btn -> {
            DonutAuctionOrdersClient.syncAsync(config, cache, true);
        }).dimensions(left + panelWidth - 138, 79, 74, 17).build();

        clearCacheBtn = ButtonWidget.builder(Text.literal("Clear"), btn -> {
            cache.clear();
            refreshData(true);
        }).dimensions(left + panelWidth - 61, 79, 55, 17).build();

        // Scrollable Lists (only active list is visible)
        int listTop = 113;
        int listBottom = this.height - 15;
        listWidget = new ProfitListWidget(this.client, panelWidth - 12, Math.max(40, listBottom - listTop), listTop, left + 6);
        metaListWidget = new MetaListWidget(this.client, panelWidth - 12, Math.max(40, listBottom - listTop), listTop, left + 6);

        this.addDrawableChild(bestMetaBtn);
        this.addDrawableChild(metaCrafterBtn);
        this.addDrawableChild(metaVillagersBtn);
        this.addDrawableChild(metaSmeltingBtn);
        this.addDrawableChild(metaBonemealBtn);

        this.addDrawableChild(craftingTabBtn);
        this.addDrawableChild(topTabBtn);
        this.addDrawableChild(favoritesTabBtn);
        this.addDrawableChild(curedToggleBtn);
        this.addDrawableChild(booksOnlyBtn);
        this.addDrawableChild(bonemealSourceBtn);
        this.addDrawableChild(profitableOnlyBtn);

        this.addDrawableChild(searchField);
        this.addDrawableChild(syncOrdersBtn);
        this.addDrawableChild(clearCacheBtn);
        this.addDrawableChild(listWidget);
        this.addDrawableChild(metaListWidget);

        updateVisibility();
        refreshData(true);
    }

    private void switchMainTab(MetaTab target) {
        this.mainTab = target;
        updateVisibility();
        refreshData(true);
    }

    private void updateVisibility() {
        boolean isCrafter = mainTab == MetaTab.CRAFTER;
        boolean isVillager = mainTab == MetaTab.VILLAGERS;
        boolean isBonemeal = mainTab == MetaTab.BONEMEAL;

        craftingTabBtn.visible = isCrafter;
        topTabBtn.visible = isCrafter;
        favoritesTabBtn.visible = isCrafter;

        curedToggleBtn.visible = isVillager;
        booksOnlyBtn.visible = isVillager;

        bonemealSourceBtn.visible = isBonemeal;

        listWidget.visible = isCrafter;
        metaListWidget.visible = !isCrafter;
    }

    private Text getProfitableLabel() {
        return Text.literal(config.profitableOnly ? "Profit Only: ON" : "Profit Only: OFF");
    }

    private Text getFavoritesLabel() {
        int count = config.favoriteItemIds != null ? config.favoriteItemIds.size() : 0;
        return Text.literal(count > 0 ? "★ Favs (" + count + ")" : "☆ Favs");
    }

    private Text getCuredLabel() {
        return Text.literal(villagerCured ? "Cured (1x): ON" : "Cured (1x): OFF");
    }

    private Text getBooksLabel() {
        return Text.literal(villagerBooksOnly ? "Books Only" : "All Trades");
    }

    private Text getBonemealSourceLabel() {
        return Text.literal("Source: " + bonemealSource.buttonLabel());
    }

    private void refreshData(boolean force) {
        if (force || cache.getVersion() != lastCacheVersion) {
            lastCacheVersion = cache.getVersion();
            allEntries = RecipeCostResolver.calculateAll(config, cache);
            if (mainTab == MetaTab.VILLAGERS) {
                allMetaRows = VillagerTradeData.compute(config, cache, villagerCured, villagerBooksOnly);
            } else if (mainTab == MetaTab.SMELTING) {
                allMetaRows = SmeltingData.compute(config, cache);
            } else if (mainTab == MetaTab.BONEMEAL) {
                allMetaRows = BonemealData.compute(config, cache, bonemealSource);
            }
        }
        rebuildActiveList();
    }

    private void rebuildActiveList() {
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        if (mainTab == MetaTab.CRAFTER) {
            List<ProfitEntry> filtered = new ArrayList<>();
            for (ProfitEntry entry : allEntries) {
                if (activeTab == Tab.FAVORITES && !config.isFavorite(entry.outputId().toString())) continue;
                if (config.profitableOnly && entry.netProfit() <= 0) continue;
                if (!query.isEmpty() && !matchesCrafterQuery(entry, query)) continue;
                filtered.add(entry);
            }
            if (activeTab == Tab.TOP_PROFIT || activeTab == Tab.FAVORITES) {
                filtered.sort(Comparator.comparingDouble(ProfitEntry::netProfit).reversed()
                        .thenComparing(Comparator.comparingDouble(ProfitEntry::roiPercent).reversed()));
            } else {
                filtered.sort(Comparator.comparing(e -> e.outputStack().getName().getString()));
            }
            listWidget.setFavorites(config.favoriteItemIds);
            listWidget.setEntries(filtered);
            if (favoritesTabBtn != null) favoritesTabBtn.setMessage(getFavoritesLabel());
        } else {
            List<MetaRow> filtered = new ArrayList<>();
            for (MetaRow row : allMetaRows) {
                if (config.profitableOnly && (!row.hasAllPrices() || row.profit() <= 0)) continue;
                if (!query.isEmpty()) {
                    boolean match = row.title().toLowerCase(Locale.ROOT).contains(query)
                            || row.subtitle().toLowerCase(Locale.ROOT).contains(query)
                            || row.infoText().toLowerCase(Locale.ROOT).contains(query);
                    if (!match) continue;
                }
                filtered.add(row);
            }
            metaListWidget.setRows(filtered);
        }
    }

    private boolean matchesCrafterQuery(ProfitEntry entry, String query) {
        if (entry.outputStack().getName().getString().toLowerCase(Locale.ROOT).contains(query)) return true;
        if (entry.outputId().toString().toLowerCase(Locale.ROOT).contains(query)) return true;
        return entry.allIngredients().stream()
                .anyMatch(ing -> ing.stack().getName().getString().toLowerCase(Locale.ROOT).contains(query));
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

    private void renderStyledButton(DrawContext context, ButtonWidget button, boolean selected, boolean positiveAccent) {
        if (button == null || !button.visible) return;
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        boolean hovered = button.isHovered();

        int bg = selected ? (hovered ? 0xEE4A3114 : 0xEE38240E) : (hovered ? 0xEE3A2815 : 0xEE221A12);
        int outer = selected ? YELLOW_OUTLINE : (hovered ? 0xFFFEF08A : ORANGE_OUTLINE);
        int inner = selected ? ORANGE_OUTLINE : (hovered ? YELLOW_OUTLINE : 0xFF9A3412);
        int textColor = selected ? (positiveAccent ? 0xFF4ADE80 : 0xFFFEF08A) : (hovered ? 0xFFFFFFFF : 0xFFFEF3C7);

        context.fill(x, y, x + w, y + h, bg);
        drawRectBorder(context, x, y, w, h, outer);
        drawRectBorder(context, x + 1, y + 1, w - 2, h - 2, inner);
        context.drawCenteredTextWithShadow(this.textRenderer, button.getMessage(), x + w / 2, y + (h - 8) / 2, textColor);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (cache.getVersion() != lastCacheVersion) {
            refreshData(false);
        }

        if (mainTab == MetaTab.CRAFTER) {
            ProfitEntry clicked = listWidget.consumeSelectedEntry();
            if (clicked != null && this.client != null) {
                this.client.setScreen(new RecipeDetailScreen(this, clicked, config, cache));
                return;
            }
        } else {
            MetaRow clicked = metaListWidget.consumeSelectedRow();
            if (clicked != null && this.client != null) {
                this.client.setScreen(new MetaDetailScreen(this, clicked));
                return;
            }
        }

        
        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;
        int top = 5;
        int bottom = this.height - 3;

        context.fill(left, top, left + panelWidth, bottom, PANEL_BG);
        drawDoubleBorder(context, left, top, left + panelWidth, bottom);
        context.fill(left + 2, 38, left + panelWidth - 2, 39, ORANGE_OUTLINE);

        super.render(context, mouseX, mouseY, delta);

        if (syncOrdersBtn != null) {
            boolean syncing = DonutAuctionOrdersClient.isSyncing();
            syncOrdersBtn.active = !syncing;
            syncOrdersBtn.setMessage(Text.literal(syncing ? "Syncing..." : "Sync Orders"));
        }

        // Theme all buttons
        renderStyledButton(context, metaCrafterBtn, mainTab == MetaTab.CRAFTER, false);
        renderStyledButton(context, metaVillagersBtn, mainTab == MetaTab.VILLAGERS, false);
        renderStyledButton(context, metaSmeltingBtn, mainTab == MetaTab.SMELTING, false);
        renderStyledButton(context, metaBonemealBtn, mainTab == MetaTab.BONEMEAL, false);

        renderStyledButton(context, craftingTabBtn, activeTab == Tab.CRAFTING_PROFIT, false);
        renderStyledButton(context, topTabBtn, activeTab == Tab.TOP_PROFIT, false);
        renderStyledButton(context, favoritesTabBtn, activeTab == Tab.FAVORITES, false);
        renderStyledButton(context, curedToggleBtn, villagerCured, true);
        renderStyledButton(context, booksOnlyBtn, villagerBooksOnly, false);
        renderStyledButton(context, bonemealSourceBtn, bonemealSource != BonemealData.Source.BONE_MEAL, true);
        renderStyledButton(context, profitableOnlyBtn, config.profitableOnly, true);
        renderStyledButton(context, syncOrdersBtn, false, false);
        renderStyledButton(context, clearCacheBtn, false, false);

        if (searchField != null) {
            drawRectBorder(context, searchField.getX() - 1, searchField.getY() - 1,
                    searchField.getWidth() + 2, searchField.getHeight() + 2,
                    searchField.isFocused() ? YELLOW_OUTLINE : ORANGE_OUTLINE);
        }

        BestMetaScreen.drawRainbowBox(context, this.textRenderer, bestMetaBtn, 0f);

        // Dynamic Header Icon + Title per Tab (top-left) + BartSnipSnip head & title (top-right)
        int iconX = left + 8;
        int iconY = 10;
        drawDoubleBorder(context, iconX - 2, iconY - 2, iconX + 26, iconY + 26);
        MetaIcons.drawTabIcon(context, mainTab, iconX, iconY);

        int maxLeftW = Math.max(80, panelWidth - 48);
        Matrix3x2fStack m = context.getMatrices();
        if (panelWidth >= 290) {
            String brandLine1 = "BartSnipSnip's";
            String brandLine2 = "Ultimate Donut SMP Metas";
            float s1 = 0.9f;
            float s2 = 0.72f;
            int w1 = Math.round(this.textRenderer.getWidth(brandLine1) * s1);
            int w2 = Math.round(this.textRenderer.getWidth(brandLine2) * s2);
            int brandTextW = Math.max(w1, w2);
            int headSize = 20;
            int badgeW = 4 + headSize + 5 + brandTextW + 6;
            int badgeRight = left + panelWidth - 6;
            int badgeLeft = badgeRight - badgeW;
            int badgeTop = 8;
            int badgeBottom = 36;

            context.fill(badgeLeft, badgeTop, badgeRight, badgeBottom, 0xCC140F0A);
            drawRectBorder(context, badgeLeft, badgeTop, badgeW, badgeBottom - badgeTop, ORANGE_OUTLINE);

            int headX = badgeLeft + 4;
            int headY = badgeTop + 4;
            drawRectBorder(context, headX - 1, headY - 1, headSize + 2, headSize + 2, YELLOW_OUTLINE);
            MetaIcons.drawBartSnipSnipHead(context, headX, headY, headSize);

            int brandTextX = headX + headSize + 5;
            m.pushMatrix();
            m.translate(brandTextX, badgeTop + 5);
            m.scale(s1, s1);
            context.drawTextWithShadow(this.textRenderer, brandLine1, 0, 0, 0xFFFEF08A);
            m.popMatrix();

            m.pushMatrix();
            m.translate(brandTextX, badgeTop + 17);
            m.scale(s2, s2);
            context.drawTextWithShadow(this.textRenderer, brandLine2, 0, 0, 0xFFFDBA74);
            m.popMatrix();

            maxLeftW = Math.max(60, badgeLeft - (iconX + 34) - 6);
        }

        String headerTitle = switch (mainTab) {
            case CRAFTER -> "Crafter Calculator";
            case VILLAGERS -> "Villagers";
            case SMELTING -> "Smelting";
            case BONEMEAL -> "Bonemeal Farms";
        };
        float titleScale = maxLeftW >= 150 ? 1.15f : 0.95f;
        m.pushMatrix();
        m.translate(iconX + 34, 11);
        m.scale(titleScale, titleScale);
        String drawnTitle = this.textRenderer.getWidth(headerTitle) * titleScale > maxLeftW
                ? this.textRenderer.trimToWidth(headerTitle, (int) (maxLeftW / titleScale) - 6) + "..."
                : headerTitle;
        context.drawTextWithShadow(this.textRenderer, drawnTitle, 0, 0, 0xFFFEF08A);
        m.popMatrix();

        String metaLine = switch (mainTab) {
            case CRAFTER -> "Min " + NumberFormatUtil.formatInt(config.minOrderVolume) + "+ · " + DonutAuctionOrdersClient.getStatusText();
            case VILLAGERS -> (villagerCured ? "1x Cured ACTIVE (-6 / -25)" : "Uncured Base Prices") + " · " + cache.getCachedItemCount() + " cached";
            case SMELTING -> {
                double charcoal = SmeltingData.getCharcoalPrice(cache);
                yield "Charcoal " + NumberFormatUtil.formatMoney(charcoal) + " (÷8 = " + NumberFormatUtil.formatMoney(charcoal / 8.0) + "/item)";
            }
            case BONEMEAL -> {
                double raw = BonemealData.getRawSourcePrice(cache, bonemealSource);
                double eff = BonemealData.getEffectiveBoneMealPrice(cache, bonemealSource);
                if (bonemealSource == BonemealData.Source.BONE_MEAL) {
                    yield "Bone Meal: " + NumberFormatUtil.formatMoney(eff) + " · Margin / BM";
                }
                yield bonemealSource.displayName() + " " + NumberFormatUtil.formatMoney(raw)
                        + " (÷" + (int) bonemealSource.yieldPerItem() + " = " + NumberFormatUtil.formatMoney(eff) + "/BM)";
            }
        };
        if (this.textRenderer.getWidth(metaLine) > maxLeftW) {
            metaLine = this.textRenderer.trimToWidth(metaLine, maxLeftW - 6) + "...";
        }
        context.drawTextWithShadow(this.textRenderer, metaLine, iconX + 34, 26, 0xFFFDBA74);

        // Column header strip
        int headerY = 101;
        int colBase = left + 12;
        int rowW = panelWidth - 24;
        int profitX = colBase + rowW - 54;
        int payoutX = profitX - 54;
        int costX = payoutX - 52;
        context.fill(left + 6, headerY - 3, left + panelWidth - 6, headerY + 11, 0xEE140F0A);
        drawRectBorder(context, left + 6, headerY - 3, panelWidth - 12, 14, ORANGE_OUTLINE);

        if (mainTab == MetaTab.CRAFTER) {
            context.drawTextWithShadow(this.textRenderer, "Item", colBase + 6, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, "Ingredients", colBase + 112, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, "Cost", costX, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, "Payout", payoutX, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, "Profit", profitX, headerY, 0xFFFDE047);
        } else {
            context.drawTextWithShadow(this.textRenderer, mainTab == MetaTab.VILLAGERS ? "Trade" : (mainTab == MetaTab.SMELTING ? "Output" : "Crop"), colBase + 6, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, mainTab == MetaTab.VILLAGERS ? "Cost / Cure" : (mainTab == MetaTab.SMELTING ? "Input + Fuel" : "Crop $"), colBase + 132, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, mainTab == MetaTab.BONEMEAL ? "BM $" : "Cost", costX, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, mainTab == MetaTab.BONEMEAL ? "Val/BM" : "Payout", payoutX, headerY, 0xFFFDE047);
            context.drawTextWithShadow(this.textRenderer, mainTab == MetaTab.BONEMEAL ? "Profit/BM" : "Profit", profitX - 2, headerY, 0xFFFDE047);
        }

        // Empty states
        boolean empty = (mainTab == MetaTab.CRAFTER) ? listWidget.isEmpty() : metaListWidget.isEmpty();
        if (empty) {
            String msg = DonutAuctionOrdersClient.isSyncing()
                    ? "Syncing /orders from donut.auction..."
                    : (mainTab == MetaTab.CRAFTER && activeTab == Tab.FAVORITES
                        ? "No favorites yet. Click any recipe to star it."
                        : "No matching items with current filters/orders.");
            context.drawCenteredTextWithShadow(this.textRenderer, msg, this.width / 2, (113 + this.height - 15) / 2, 0xFFFED7AA);
        }

        // Crafter hover tooltip
        if (mainTab == MetaTab.CRAFTER) {
            ProfitEntry hovered = listWidget.getHoveredEntry(mouseX, mouseY);
            if (hovered != null) {
                List<Text> tooltip = new ArrayList<>();
                tooltip.add(Text.literal(hovered.outputStack().getName().getString() + " (x" + hovered.outputCount() + ")").withColor(0xFDE047));
                tooltip.add(Text.literal("Craft Cost: " + NumberFormatUtil.formatMoney(hovered.totalCraftCost())).withColor(0xFEF3C7));
                tooltip.add(Text.literal("Valid Payout: " + NumberFormatUtil.formatMoney(hovered.validOrderPayout())
                        + " (" + NumberFormatUtil.formatInt(hovered.validOrderVolume()) + " req)").withColor(0xFB923C));
                tooltip.add(Text.literal("Net Profit: " + NumberFormatUtil.formatSignedMoney(hovered.netProfit()))
                        .withColor(hovered.netProfit() >= 0 ? 0x4ADE80 : 0xF87171));
                for (ProfitEntry.IngredientLine ing : hovered.allIngredients()) {
                    tooltip.add(Text.literal(" - " + ing.count() + "x " + ing.stack().getName().getString()
                            + " (" + NumberFormatUtil.formatMoney(ing.subtotal()) + ")").withColor(0xE2E8F0));
                }
                context.drawTooltip(this.textRenderer, tooltip, mouseX, mouseY);
            }
        }

        context.drawCenteredTextWithShadow(this.textRenderer, "BartSnipSnip's Ultimate Donut SMP Metas · Orders-only · ESC to close", this.width / 2, this.height - 12, 0xFFFDBA74);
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
