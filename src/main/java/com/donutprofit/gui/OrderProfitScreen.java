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
 *   1. Crafting Profit - Alphabetical catalog of craftable items with valid 1,000+ orders
 *   2. Top Profit      - Sorted by highest net profit first (descending)
 */
public final class OrderProfitScreen extends Screen {
    public enum Tab {
        CRAFTING_PROFIT,
        TOP_PROFIT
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
    private ButtonWidget profitableOnlyBtn;
    private ButtonWidget syncOrdersBtn;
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
        int panelWidth = Math.min(this.width - 28, 668);
        int left = centerX - panelWidth / 2;

        // Tab Row
        craftingTabBtn = ButtonWidget.builder(Text.literal("Crafting Profit"), btn -> {
            activeTab = Tab.CRAFTING_PROFIT;
            updateTabStates();
            rebuildList();
        }).dimensions(left + 6, 36, 128, 20).build();

        topTabBtn = ButtonWidget.builder(Text.literal("Top Profit"), btn -> {
            activeTab = Tab.TOP_PROFIT;
            updateTabStates();
            rebuildList();
        }).dimensions(left + 138, 36, 128, 20).build();

        profitableOnlyBtn = ButtonWidget.builder(getProfitableLabel(), btn -> {
            config.profitableOnly = !config.profitableOnly;
            config.save();
            btn.setMessage(getProfitableLabel());
            rebuildList();
        }).dimensions(left + panelWidth - 140, 36, 134, 20).build();

        // Search input
        searchField = new TextFieldWidget(
                this.textRenderer,
                left + 6,
                61,
                panelWidth - 208,
                18,
                Text.translatable("screen.donutprofit.search")
        );
        searchField.setPlaceholder(Text.literal("Search output item or ingredient..."));
        searchField.setText(searchQuery);
        searchField.setChangedListener(value -> {
            searchQuery = value;
            rebuildList();
        });

        syncOrdersBtn = ButtonWidget.builder(Text.literal("Sync Orders"), btn -> {
            DonutAuctionOrdersClient.syncAsync(config, cache, true);
        }).dimensions(left + panelWidth - 196, 60, 86, 20).build();

        ButtonWidget clearCacheBtn = ButtonWidget.builder(Text.literal("Clear Cache"), btn -> {
            cache.clear();
            refreshEntries(true);
        }).dimensions(left + panelWidth - 106, 60, 100, 20).build();

        // Scrollable Profit List
        int listTop = 102;
        int listBottom = this.height - 28;
        listWidget = new ProfitListWidget(
                this.client,
                panelWidth - 12,
                Math.max(40, listBottom - listTop),
                listTop,
                left + 6
        );

        this.addDrawableChild(craftingTabBtn);
        this.addDrawableChild(topTabBtn);
        this.addDrawableChild(profitableOnlyBtn);
        this.addDrawableChild(searchField);
        this.addDrawableChild(syncOrdersBtn);
        this.addDrawableChild(clearCacheBtn);
        this.addDrawableChild(listWidget);

        updateTabStates();
        refreshEntries(true);
    }

    private Text getProfitableLabel() {
        return Text.literal(config.profitableOnly ? "Profitable Only: ON" : "Profitable Only: OFF");
    }

    private void updateTabStates() {
        craftingTabBtn.active = activeTab != Tab.CRAFTING_PROFIT;
        topTabBtn.active = activeTab != Tab.TOP_PROFIT;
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
            if (config.profitableOnly && entry.netProfit() <= 0) {
                continue;
            }
            if (!query.isEmpty() && !matchesQuery(entry, query)) {
                continue;
            }
            filtered.add(entry);
        }

        if (activeTab == Tab.TOP_PROFIT) {
            // Highest net profit first, tie-broken by ROI percentage
            filtered.sort(Comparator.comparingDouble(ProfitEntry::netProfit).reversed()
                    .thenComparing(Comparator.comparingDouble(ProfitEntry::roiPercent).reversed()));
        } else {
            filtered.sort(Comparator.comparing(e -> e.outputStack().getName().getString()));
        }

        listWidget.setEntries(filtered);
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

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        if (cache.getVersion() != lastCacheVersion) {
            refreshEntries(false);
        }

        this.renderBackground(context, mouseX, mouseY, delta);

        int panelWidth = Math.min(this.width - 28, 668);
        int left = (this.width - panelWidth) / 2;
        int top = 6;
        int bottom = this.height - 8;

        // Outer window panel with yellow & orange double outlines
        context.fill(left, top, left + panelWidth, bottom, PANEL_BG);
        drawDoubleBorder(context, left, top, left + panelWidth, bottom);

        // Header divider line in orange/yellow
        context.fill(left + 2, 31, left + panelWidth - 2, 32, ORANGE_OUTLINE);

        super.render(context, mouseX, mouseY, delta);

        // BartSnipSnip player head framed in yellow/orange next to the top title
        int headX = left + 8;
        int headY = 11;
        drawDoubleBorder(context, headX - 2, headY - 2, headX + 18, headY + 18);
        PlayerSkinDrawer.draw(context, getOwnerSkinTextures(), headX, headY, 16);

        // Mod title next to BartSnipSnip head
        context.drawTextWithShadow(
                this.textRenderer,
                this.title,
                headX + 24,
                15,
                0xFFFEF08A
        );

        if (syncOrdersBtn != null) {
            boolean syncing = DonutAuctionOrdersClient.isSyncing();
            syncOrdersBtn.active = !syncing;
            syncOrdersBtn.setMessage(Text.literal(syncing ? "Syncing..." : "Sync Orders"));
        }

        String meta = String.format(
                "Min Order: %s+  |  Cached: %d  |  %s",
                NumberFormatUtil.formatInt(config.minOrderVolume),
                cache.getCachedItemCount(),
                DonutAuctionOrdersClient.getStatusText()
        );
        context.drawTextWithShadow(
                this.textRenderer,
                meta,
                left + panelWidth - this.textRenderer.getWidth(meta) - 10,
                15,
                0xFFFDBA74
        );

        // Column headers above list with orange border
        int headerY = 88;
        context.fill(left + 6, headerY - 3, left + panelWidth - 6, headerY + 12, 0xEE140F0A);
        drawRectBorder(context, left + 6, headerY - 3, panelWidth - 12, 15, ORANGE_OUTLINE);
        context.drawTextWithShadow(this.textRenderer, "Item", left + 14, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Ingredients (All)", left + 146, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Craft Cost", left + 394, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Order Payout", left + 476, headerY, 0xFFFDE047);
        context.drawTextWithShadow(this.textRenderer, "Net Profit", left + 564, headerY, 0xFFFDE047);

        // Empty state helper
        if (listWidget.isEmpty()) {
            String msg = DonutAuctionOrdersClient.isSyncing()
                    ? "Syncing live /orders prices from donut.auction (AH ignored)..."
                    : (cache.getCachedItemCount() == 0
                        ? "No cached orders yet. Click Sync Orders or open DonutSMP /orders."
                        : "No craftable items match your filter and 1,000+ minimum order volume.");
            context.drawCenteredTextWithShadow(
                    this.textRenderer,
                    msg,
                    this.width / 2,
                    this.height / 2,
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

        // Bottom compliance note
        String footer = "Orders-only via donut.auction + passive /orders cache (no AH, no macros, no packets) · ESC or keybind to close";
        context.drawCenteredTextWithShadow(this.textRenderer, footer, this.width / 2, this.height - 20, 0xFFFDBA74);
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
