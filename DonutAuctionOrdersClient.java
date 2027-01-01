package com.donutprofit.api;

import com.donutprofit.DonutProfitClient;
import com.donutprofit.config.ModConfig;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.OrderListing;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Background HTTPS client for donut.auction's public v2 API.
 *
 * Strictly reads BUY ORDERS (price.order) ONLY — completely ignores all Auction House fields
 * (price.value, price.single, price.stack). Sends zero Minecraft packets or commands.
 */
public final class DonutAuctionOrdersClient {
    public static final String SOURCE_LABEL = "donut.auction /orders";
    private static final String MARKET_BASE_URL = "https://api.donut.auction/v2/market";
    private static final int PAGE_SIZE = 100;
    private static final int MAX_PAGES = 30;

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final AtomicBoolean SYNCING = new AtomicBoolean(false);
    private static volatile long lastAttemptMs = 0L;
    private static volatile long lastSuccessMs = 0L;
    private static volatile int lastOrderCount = 0;
    private static volatile String statusText = "Orders API: Ready";

    private DonutAuctionOrdersClient() {}

    public static void maybeAutoSync(ModConfig config, ItemPriceCache cache) {
        if (!config.enableDonutAuctionOrdersSync || SYNCING.get()) {
            return;
        }
        long refreshMinutes = Math.max(1, config.donutAuctionRefreshMinutes);
        long intervalMs = refreshMinutes * 60_000L;
        long now = System.currentTimeMillis();
        if (lastAttemptMs == 0L || (now - lastAttemptMs) >= intervalMs) {
            syncAsync(config, cache, false);
        }
    }

    public static void syncAsync(ModConfig config, ItemPriceCache cache, boolean manual) {
        if (!SYNCING.compareAndSet(false, true)) {
            return;
        }
        lastAttemptMs = System.currentTimeMillis();
        statusText = manual ? "Orders API: Syncing..." : "Orders API: Auto-syncing...";

        Thread worker = new Thread(() -> {
            try {
                List<OrderListing> fetched = fetchAllOrderListings();
                cache.replaceOrdersBySource(SOURCE_LABEL, fetched);
                lastOrderCount = fetched.size();
                lastSuccessMs = System.currentTimeMillis();
                statusText = "Orders API: " + fetched.size() + " synced";
                DonutProfitClient.LOGGER.info("Synced {} /orders prices from donut.auction (AH ignored).", fetched.size());
            } catch (Exception e) {
                statusText = "Orders API: Sync failed";
                DonutProfitClient.LOGGER.warn("Failed to sync /orders prices from donut.auction", e);
            } finally {
                SYNCING.set(false);
            }
        }, "DonutProfit-OrdersSync");
        worker.setDaemon(true);
        worker.start();
    }

    private static List<OrderListing> fetchAllOrderListings() throws Exception {
        List<OrderListing> collected = new ArrayList<>();
        long nowMs = System.currentTimeMillis();
        int totalCount = Integer.MAX_VALUE;

        for (int page = 0; page < MAX_PAGES; page++) {
            int offset = page * PAGE_SIZE;
            if (offset >= totalCount) {
                break;
            }

            String url = MARKET_BASE_URL + "?sort=order&limit=" + PAGE_SIZE + "&offset=" + offset;
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofSeconds(12))
                    .header("User-Agent", "BartSnipSnip-Crafter-Tracking-Mod/1.0")
                    .header("Accept", "application/json")
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("HTTP " + response.statusCode() + " from donut.auction");
            }

            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            if (root.has("count") && !root.get("count").isJsonNull()) {
                totalCount = root.get("count").getAsInt();
            }

            if (!root.has("items") || !root.get("items").isJsonArray()) {
                break;
            }
            JsonArray items = root.getAsJsonArray("items");
            if (items.isEmpty()) {
                break;
            }

            int activeOrdersOnPage = 0;
            for (JsonElement element : items) {
                if (!element.isJsonObject()) {
                    continue;
                }
                OrderListing listing = parseOrderOnly(element.getAsJsonObject(), nowMs);
                if (listing != null) {
                    collected.add(listing);
                    activeOrdersOnPage++;
                } else {
                    // Check whether the sort=order stream has reached null/zero orders
                    JsonObject entry = element.getAsJsonObject();
                    if (entry.has("price") && entry.get("price").isJsonObject()) {
                        JsonObject priceObj = entry.getAsJsonObject("price");
                        if (priceObj.has("order") && priceObj.get("order").isJsonObject()) {
                            JsonObject orderObj = priceObj.getAsJsonObject("order");
                            if (orderObj.has("price") && !orderObj.get("price").isJsonNull()
                                    && orderObj.get("price").getAsDouble() > 0) {
                                activeOrdersOnPage++;
                            }
                        }
                    }
                }
            }

            if (activeOrdersOnPage == 0 || items.size() < PAGE_SIZE) {
                break;
            }
        }

        return collected;
    }

    /**
     * Extracts ONLY the buy order price & unitsWanted from a donut.auction market entry.
     * Skips AH prices, shards, enchanted variants, and custom-named items so recipes match cleanly.
     */
    private static OrderListing parseOrderOnly(JsonObject entry, long nowMs) {
        if (!entry.has("item") || !entry.get("item").isJsonObject()) {
            return null;
        }
        if (!entry.has("price") || !entry.get("price").isJsonObject()) {
            return null;
        }

        JsonObject itemObj = entry.getAsJsonObject("item");
        JsonObject priceObj = entry.getAsJsonObject("price");

        // Strictly read price.order ONLY — never fall back to AH price.value / single / stack
        if (!priceObj.has("order") || !priceObj.get("order").isJsonObject()) {
            return null;
        }
        JsonObject orderObj = priceObj.getAsJsonObject("order");
        if (!orderObj.has("price") || orderObj.get("price").isJsonNull()) {
            return null;
        }
        double orderPrice = orderObj.get("price").getAsDouble();
        if (orderPrice <= 0.0) {
            return null;
        }

        // Skip shards, enchanted items, and custom displayName variants (e.g. potions/specials)
        if (itemObj.has("isShard") && !itemObj.get("isShard").isJsonNull() && itemObj.get("isShard").getAsBoolean()) {
            return null;
        }
        if (itemObj.has("displayName") && !itemObj.get("displayName").isJsonNull()) {
            String displayName = itemObj.get("displayName").getAsString();
            if (!displayName.isBlank()) {
                return null;
            }
        }
        if (!itemObj.has("itemName") || itemObj.get("itemName").isJsonNull()) {
            return null;
        }
        String rawName = itemObj.get("itemName").getAsString();
        if (rawName == null || rawName.isBlank()) {
            return null;
        }

        // Allow single-enchantment enchanted_book buy orders (keyed as minecraft:enchanted_book[mending:1])
        String cacheKey;
        if (itemObj.has("enchantments") && itemObj.get("enchantments").isJsonArray()
                && !itemObj.getAsJsonArray("enchantments").isEmpty()) {
            JsonArray enchants = itemObj.getAsJsonArray("enchantments");
            if (!"enchanted_book".equals(rawName) || enchants.size() != 1 || !enchants.get(0).isJsonObject()) {
                return null;
            }
            JsonObject ench = enchants.get(0).getAsJsonObject();
            if (!ench.has("name") || ench.get("name").isJsonNull() || !ench.has("level") || ench.get("level").isJsonNull()) {
                return null;
            }
            String enchName = ench.get("name").getAsString().trim();
            int enchLevel = ench.get("level").getAsInt();
            if (enchName.isBlank() || enchLevel <= 0) {
                return null;
            }
            cacheKey = "minecraft:enchanted_book[" + enchName + ":" + enchLevel + "]";
        } else {
            Identifier itemId = Identifier.tryParse("minecraft:" + rawName);
            if (itemId == null || !Registries.ITEM.containsId(itemId)) {
                return null;
            }
            cacheKey = itemId.toString();
        }

        int unitsWanted = 0;
        if (orderObj.has("unitsWanted") && !orderObj.get("unitsWanted").isJsonNull()) {
            double rawUnits = orderObj.get("unitsWanted").getAsDouble();
            unitsWanted = (int) Math.min(Integer.MAX_VALUE, Math.max(0L, Math.round(rawUnits)));
        }
        if (unitsWanted <= 0) {
            return null;
        }

        return new OrderListing(
                cacheKey,
                orderPrice,
                unitsWanted,
                unitsWanted,
                nowMs,
                SOURCE_LABEL
        );
    }

    public static boolean isSyncing() {
        return SYNCING.get();
    }

    public static int getLastOrderCount() {
        return lastOrderCount;
    }

    public static long getLastSuccessMs() {
        return lastSuccessMs;
    }

    public static String getStatusText() {
        return statusText;
    }
}
