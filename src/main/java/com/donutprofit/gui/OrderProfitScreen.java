package com.donutprofit.gui;

import com.donutprofit.api.DonutAuctionOrdersClient;
import com.donutprofit.config.ModConfig;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.ProfitEntry;
import com.donutprofit.recipe.RecipeCostResolver;
import com.donutprofit.util.NumberFormatUtil;
import com.mojang.authlib.GameProfile;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.PlayerSkinDrawer;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.DefaultSkinHelper;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.text.Text;
import org.joml.Matrix3x2fStack;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Keybind-opened GUI screen displaying DonutSMP /orders crafting profit calculations.
 *
 * Tabs:
 *   1. Crafting   - Alphabetical catalog of craftable items with valid 1,000+ orders
 *   2. Top Profit - Sorted by highest net profit first (descending)
 *   3. Favorites  - Pinned recipes sorted by highest net profit first, keeping all prices
 */
public final class OrderProfitScreen extends Screen {
    public enum Tab {
        CRAFTING_PROFIT,
        TOP_PROFIT,
        FAVORITES
    }

    private static final String OWNER_USERNAME = "BartSnipSnip";
    private static final int YELLOW_OUTLINE = 0xFFFACC15;
    private static final int ORANGE_OUTLINE = 0xFFF97316;
    private static final int PANEL_BG = 0xEE1F1912;

    private static volatile GameProfile cachedOwnerProfile;

    private final Screen parent;
    private final ModConfig config;
    private final ItemPriceCache cache;

    private Tab activeTab = Tab.CRAFTING_PROFIT;
    private String searchQuery = "";
    private long lastCacheVersion = -1L;
    private List<ProfitEntry> allEntries = List.of();

    private ButtonWidget craftingTabBtn;
    private ButtonWidget topTabBtn;
    private ButtonWidget favoritesTabBtn;
    private ButtonWidget profitableOnlyBtn;
    private ButtonWidget syncOrdersBtn;
    private ButtonWidget clearCacheBtn;
    private TextFieldWidget searchField;
    private ProfitListWidget listWidget;

    public OrderProfitScreen(Screen parent, ModConfig config, ItemPriceCache cache) {
        super(Text.translatable("screen.donutprofit.title"));
        this.parent = parent;
        this.config = config;
        this.cache = cache;
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int panelWidth = Math.min(this.width - 16, 460);
        int left = centerX - panelWidth / 2;

        // Tab Row (compact for GUI Scale 3+)
        craftingTabBtn = ButtonWidget.builder(Text.literal("Crafting"), btn -> {
            activeTab = Tab.CRAFTING_PROFIT;
            updateTabStates();
            rebuildList();
        }).dimensions(left + 6, 44, 64, 18).build();

        topTabBtn = ButtonWidget.builder(Text.literal("Top Profit"), btn -> {
            activeTab = Tab.TOP_PROFIT;
            updateTabStates();
            rebuildList();
        }).dimensions(left + 73, 44, 68, 18).build();

        favoritesTabBtn = ButtonWidget.builder(getFavoritesLabel(), btn -> {
            activeTab = Tab.FAVORITES;
            updateTabStates();
            rebuildList();
        }).dimensions(left + 144, 44, 78, 18).build();

        profitableOnlyBtn = ButtonWidget.builder(getProfitableLabel(), btn -> {
            config.profitableOnly = !config.profitableOnly;
            config.save();
            btn.setMessage(getProfitableLabel());
            rebuildList();
        }).dimensions(left + panelWidth - 108, 44, 102, 18).build();

        // Search input + action buttons
        searchField = new TextFieldWidget(
                this.textRenderer,
                left + 6,
                66,
                Math.max(80, panelWidth - 154),
                16,
                Text.translatable("screen.donutprofit.search")
        );
        searchField.setPlaceholder(Text.literal("Search item or ingredient..."));
        searchField.setText(searchQuery);
        searchField.setChangedListener(value -> {
            searchQuery = value;
            rebuildList();
        });

        syncOrdersBtn = ButtonWidget.builder(Text.literal("Sync Orders"), btn -> {
            DonutAuctionOrdersClient.syncAsync(config, cache, true);
        }).dimensions(left + panelWidth - 142, 65, 74, 18).build();

        clearCacheBtn = ButtonWidget.builder(Text.literal("Clear"), btn -> {
            cache.clear();
            refreshEntries(true);
        }).dimensions(left + panelWidth - 64, 65, 58, 18).build();

        // Scrollable Profit List
        int listTop = 101;
        int listBottom = this.height - 16;
        listWidget = new ProfitListWidget(
                this.client,
                panelWidth - 12,
                Math.max(40, listBottom - listTop),
                listTop,
                left + 6
        );

        this.addDrawableChild(craftingTabBtn);
        this.addDrawableChild(topTabBtn);
        this.addDrawableChild(favoritesTabBtn);
        this.addDrawableChild(profitableOnlyBtn);
        this.addDrawableChild(searchField);
        this.addDrawableChild(syncOrdersBtn);
        this.addDrawableChild(clearCacheBtn);
        this.addDrawableChild(listWidget);

        updateTabStates();
        refreshEntries(true);
    }

    private Text getProfitableLabel() {
        return Text.literal(config.profitableOnly ? "Profit Only: ON" : "Profit Only: OFF");
    }

    private Text getFavoritesLabel() {
        int count = config.favoriteItemIds != null ? config.favoriteItemIds.size() : 0;
        return Text.literal(count > 0 ? "★ Favs (" + count + ")" : "☆ Favorites");
    }

    private void updateTabStates() {
        craftingTabBtn.active = activeTab != Tab.CRAFTING_PROFIT;
        topTabBtn.active = activeTab != Tab.TOP_PROFIT;
        if (favoritesTabBtn != null) {
            favoritesTabBtn.active = activeTab != Tab.FAVORITES;
            favoritesTabBtn.setMessage(getFavoritesLabel());
        }
    }

    private void refreshEntries(boolean force) {
        if (force || cache.getVersion() != lastCacheVersion) {
            lastCacheVersion = cache.getVersion();
            allEntries = RecipeCostResolver.calculateAll(config, cache);
        }
        rebuildList();
    }

    private void rebuildList() {
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<ProfitEntry> filtered = new ArrayList<>();

        for (ProfitEntry entry : allEntries) {
            if (activeTab == Tab.FAVORITES && !config.isFavorite(entry.outputId().toString())) {
                continue;
            }
            if (config.profitableOnly && entry.netProfit() <= 0) {
                continue;
            }
            if (!query.isEmpty() && !matchesQuery(entry, query)) {
                continue;
            }
            filtered.add(entry);
        }

        if (activeTab == Tab.TOP_PROFIT || activeTab == Tab.FAVORITES) {
            // Highest net profit first, tie-broken by ROI percentage
            filtered.sort(Comparator.comparingDouble(ProfitEntry::netProfit).reversed()
                    .thenComparing(Comparator.comparingDouble(ProfitEntry::roiPercent).reversed()));
        } else {
            filtered.sort(Comparator.comparing(e -> e.outputStack().getName().getString()));
        }

        listWidget.setFavorites(config.favoriteItemIds);
        listWidget.setEntries(filtered);
        if (favoritesTabBtn != null) {
            favoritesTabBtn.setMessage(getFavoritesLabel());
        }
    }

    private boolean matchesQuery(ProfitEntry entry, String query) {
        if (entry.outputStack().getName().getString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
        if (entry.outputId().toString().toLowerCase(Locale.ROOT).contains(query)) {
            return true;
        }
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
        // Outer yellow outline + inner orange outline
        drawRectBorder(context, x1, y1, x2 - x1, y2 - y1, YELLOW_OUTLINE);
        drawRectBorder(context, x1 + 1, y1 + 1, (x2 - x1) - 2, (y2 - y1) - 2, ORANGE_OUTLINE);
    }

    private SkinTextures getOwnerSkinTextures() {
        if (this.client == null) {
            return DefaultSkinHelper.getSkinTextures(UUID.nameUUIDFromBytes(OWNER_USERNAME.getBytes(StandardCharsets.UTF_8)));
        }
        if (cachedOwnerProfile == null) {
            GameProfile current = this.client.getGameProfile();
            if (current != null && OWNER_USERNAME.equalsIgnoreCase(current.name())) {
                cachedOwnerProfile = current;
            } else {
                UUID offlineUuid = UUID.nameUUIDFromBytes(OWNER_USERNAME.getBytes(StandardCharsets.UTF_8));
                cachedOwnerProfile = new GameProfile(offlineUuid, OWNER_USERNAME);
            }
        }
        return this.client.getSkinProvider().supplySkinTextures(cachedOwnerProfile, false).get();
    }

    private void renderStyledButton(DrawContext context, ButtonWidget button, boolean selected, boolean positiveAccent) {
        if (button == null) {
            return;
        }
        int x = button.getX();
        int y = button.getY();
        int w = button.getWidth();
        int h = button.getHeight();
        boolean hovered = button.isHovered();

        int bg;
        int outerBorder;
        int innerBorder;
        int textColor;

        if (!button.active && !selected) {
            bg = 0xEE140F0A;
            outerBorder = 0xFF78350F;
            innerBorder = 0xFF451A03;
            textColor = 0xFF9CA3AF;
        } else if (selected) {
            bg = hovered ? 0xEE4A3114 : 0xEE38240E;
            outerBorder = YELLOW_OUTLINE;
            innerBorder = ORANGE_OUTLINE;
            textColor = positiveAccent ? 0xFF4ADE80 : 0xFFFEF08A;
        } else if (hovered) {
            bg = 0xEE3A2815;
            outerBorder = 0xFFFEF08A;
            innerBorder = YELLOW_OUTLINE;
            textColor = 0xFFFFFFFF;
        } else {
            bg = 0xEE221A12;
            outerBorder = ORANGE_OUTLINE;
            innerBorder = 0xFF9A3412;
            textColor = 0xFFFEF3C7;
        }

        context.fill(x, y, x + w, y + h, bg);
        drawRectBorder(context, x, y, w, h, outerBorder);
        drawRectBorder(context, x + 1, y + 1, w - 2, h - 2, innerBorder);
        context.drawCenteredTextWithShadow(
                this.textRenderer,
                button.getMessage(),
                x + w / 2,
                y + (h - 8) / 2,
                textColor
        );
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (cache.getVersion() != lastCacheVersion) {
            refreshEntries(false);
        }

        // Open big detail view when any row is clicked
        ProfitEntry clicked = listWidget.consumeSelectedEntry();
        if (clicked != null && this.client != null) {
            this.client.setScreen(new RecipeDetailScreen(this, clicked, config, cache));
            return;
        }

        this.renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(this.width - 16, 460);
        int left = (this.width - panelWidth) / 2;
        int top = 6;
        int bottom = this.height - 4;

        // Outer window panel with yellow & orange double outlines
        context.fill(left, top, left + panelWidth, bottom, PANEL_BG);
        drawDoubleBorder(context, left, top, left + panelWidth, bottom);

        // Header divider line in orange/yellow
        context.fill(left + 2, 40, left + panelWidth - 2, 41, ORANGE_OUTLINE);

        super.render(context, mouseX, mouseY, delta);

        // Re-skin all vanilla buttons to match the dark yellow/orange GUI theme
        if (syncOrdersBtn != null) {
            boolean syncing = DonutAuctionOrdersClient.isSyncing();
            syncOrdersBtn.active = !syncing;
            syncOrdersBtn.setMessage(Text.literal(syncing ? "Syncing..." : "Sync Orders"));
        }
        renderStyledButton(context, craftingTabBtn, activeTab == Tab.CRAFTING_PROFIT, false);
        renderStyledButton(context, topTabBtn, activeTab == Tab.TOP_PROFIT, false);
        renderStyledButton(context, favoritesTabBtn, activeTab == Tab.FAVORITES, false);
        renderStyledButton(context, profitableOnlyBtn, config.profitableOnly, true);
        renderStyledButton(context, syncOrdersBtn, false, false);
        renderStyledButton(context, clearCacheBtn, false, false);

        // Matching orange/yellow outline around the search input box
        if (searchField != null) {
            drawRectBorder(
                    context,
                    searchField.getX() - 1,
                    searchField.getY() - 1,
                    searchField.getWidth() + 2,
                    searchField.getHeight() + 2,
                    searchField.isFocused() ? YELLOW_OUTLINE : ORANGE_OUTLINE
            );
        }

        // Larger BartSnipSnip player head (24x24) framed in yellow/orange double outline
        int headX = left + 8;
        int headY = 11;
        drawDoubleBorder(context, headX - 2, headY - 2, headX + 26, headY + 26);
        PlayerSkinDrawer.draw(context, getOwnerSkinTextures(), headX, headY, 24);

        // Scaled mod title sized dynamically so it fits cleanly at GUI Scale 3+
        float titleScale = panelWidth >= 420 ? 1.25f : 1.0f;
        Matrix3x2fStack matrices = context.getMatrices();
        matrices.pushMatrix();
        matrices.translate(headX + 34, 12);
        matrices.scale(titleScale, titleScale);
        context.drawTextWithShadow(this.textRenderer, this.title, 0, 0, 0xFFFEF08A);
        matrices.popMatrix();

        String meta = String.format(
                "Min: %s+ | Cached: %d | %s",
                NumberFormatUtil.formatInt(config.minOrderVolume),
                cache.getCachedItemCount(),
                DonutAuctionOrdersClient.getStatusText()
        );
        int maxMetaWidth = Math.max(80, panelWidth - 50);
        if (this.textRenderer.getWidth(meta) > maxMetaWidth) {
            meta = this.textRenderer.trimToWidth(meta, maxMetaWidth - 6) + "...";
        }
        context.drawTextWithShadow(
                this.textRenderer,
                meta,
                headX + 34,
                27,
                0xFFFDBA74
        );

        // Column headers aligned dynamically with ProfitListWidget rows
        int headerY = 89;
        int colBase = left + 12;
        int rowW = panelWidth - 24;
        int profitX = colBase + rowW - 52;
        int payoutX = profitX - 54;
        int costX = payoutX - 52;

        context.fill(left + 6, headerY - 3, left + panelWidth - 6, headerY + 11, 0xEE140F0A);
        drawRectBorder(context, left + 6, headerY - 3, panelWidth - 12, 14, ORANGE_OUTLINE);
        context.drawTextWithShadow(this.textRenderer, "Item", colBase + 6, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Ingredients", colBase + 112, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Cost", costX, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Payout", payoutX, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Profit", profitX, headerY, 0xFFFDE047);

        // Empty state helper
        if (listWidget.isEmpty()) {
            String msg;
            if (activeTab == Tab.FAVORITES) {
                msg = (config.favoriteItemIds == null || config.favoriteItemIds.isEmpty())
                        ? "No favorites yet. Click any item to star it."
                        : "No favorited items match your current filter/orders.";
            } else if (DonutAuctionOrdersClient.isSyncing()) {
                msg = "Syncing /orders from donut.auction...";
            } else if (cache.getCachedItemCount() == 0) {
                msg = "No cached orders. Click Sync Orders or open /orders.";
            } else {
                msg = "No items match filter & 1,000+ min order.";
            }
            context.drawCenteredTextWithShadow(
                    this.textRenderer,
                    msg,
                    this.width / 2,
                    listTopYFallback(),
                    0xFFFED7AA
            );
        }

        // Hover tooltip with full recipe & skipped <1,000 order breakdown
        ProfitEntry hovered = listWidget.getHoveredEntry(mouseX, mouseY);
        if (hovered != null) {
            List<Text> tooltip = new ArrayList<>();
            tooltip.add(Text.literal(hovered.outputStack().getName().getString() + " (x" + hovered.outputCount() + ")").withColor(0xFDE047));
            tooltip.add(Text.literal("Craft Cost: " + NumberFormatUtil.formatMoney(hovered.totalCraftCost())).withColor(0xFEF3C7));
            tooltip.add(Text.literal("Valid Payout: " + NumberFormatUtil.formatMoney(hovered.validOrderPayout())
                    + " (" + NumberFormatUtil.formatInt(hovered.validOrderVolume()) + " req)").withColor(0xFB923C));
            tooltip.add(Text.literal("Net Profit: " + NumberFormatUtil.formatSignedMoney(hovered.netProfit())
                    + String.format(" (%.1f%%)", hovered.roiPercent()))
                    .withColor(hovered.netProfit() >= 0 ? 0x4ADE80 : 0xF87171));

            if (!hovered.allIngredients().isEmpty()) {
                tooltip.add(Text.literal("Ingredients (" + hovered.allIngredients().size() + "):").withColor(0xFDE047));
                for (ProfitEntry.IngredientLine ing : hovered.allIngredients()) {
                    tooltip.add(Text.literal(" - " + ing.count() + "x " + ing.stack().getName().getString()
                            + " (" + NumberFormatUtil.formatMoney(ing.subtotal()) + ")")
                            .withColor(0xE2E8F0));
                }
            }

            if (hovered.usedFallback() && hovered.skippedHighestOrder() != null) {
                tooltip.add(Text.literal("Fallback: skipped " + hovered.skippedSmallOrders()
                        + " small order(s) < " + NumberFormatUtil.formatInt(config.minOrderVolume)
                        + " (highest was " + NumberFormatUtil.formatMoney(hovered.skippedHighestOrder().pricePerItem())
                        + " x" + hovered.skippedHighestOrder().remainingAmount() + ")")
                        .withColor(0xFACC15));
            }
            context.drawTooltip(this.textRenderer, tooltip, mouseX, mouseY);
        }

        // Bottom compliance note (compact)
        String footer = "Click item for big view · Orders-only · ESC to close";
        if (this.textRenderer.getWidth(footer) > panelWidth - 16) {
            footer = this.textRenderer.trimToWidth(footer, panelWidth - 22) + "...";
        }
        context.drawCenteredTextWithShadow(this.textRenderer, footer, this.width / 2, this.height - 13, 0xFFFDBA74);
    }

    private int listTopYFallback() {
        return Math.max(125, (101 + (this.height - 16)) / 2 - 4);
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
