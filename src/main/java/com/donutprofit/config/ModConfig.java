package com.donutprofit.config;

import com.donutprofit.DonutProfitClient;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("donutprofit.json");

    /** Buy orders requesting fewer items than this threshold are ignored. */
    public int minOrderVolume = 1000;

    /** Cached orders older than this many minutes are pruned automatically. */
    public int cacheTtlMinutes = 120;

    /** If true, hide craftable rows whose net profit is <= 0 by default. */
    public boolean profitableOnly = false;

    /** Case-insensitive substrings identifying a DonutSMP /orders container title. */
    public List<String> ordersTitleKeywords = List.of(
            "orders",
            "buy orders",
            "order book",
            "player orders",
            "active orders"
    );

    /**
     * When valuing crafting ingredients, allow using raw cached prices even if
     * the cached listing for an ingredient was smaller than minOrderVolume.
     * Payout evaluation ALWAYS strictly enforces minOrderVolume (1,000+).
     */
    public boolean strictVolumeForIngredients = false;

    /**
     * Fetch live /orders buy prices automatically from api.donut.auction (no AH prices used).
     * Runs over HTTPS in the background — zero in-game commands or automation.
     */
    public boolean enableDonutAuctionOrdersSync = true;

    /** Minutes between automatic background donut.auction /orders refreshes. */
    public int donutAuctionRefreshMinutes = 5;

    /** Item IDs saved to the Favorites tab (persisted in donutprofit.json). */
    public List<String> favoriteItemIds = new ArrayList<>();

    public boolean isFavorite(String itemId) {
        return favoriteItemIds != null && favoriteItemIds.contains(itemId);
    }

    public boolean toggleFavorite(String itemId) {
        if (favoriteItemIds == null) {
            favoriteItemIds = new ArrayList<>();
        }
        boolean added;
        if (favoriteItemIds.contains(itemId)) {
            favoriteItemIds.remove(itemId);
            added = false;
        } else {
            favoriteItemIds.add(itemId);
            added = true;
        }
        save();
        return added;
    }

    public static ModConfig load() {
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                ModConfig loaded = GSON.fromJson(reader, ModConfig.class);
                if (loaded != null) {
                    if (loaded.minOrderVolume < 1) {
                        loaded.minOrderVolume = 1000;
                    }
                    if (loaded.favoriteItemIds == null) {
                        loaded.favoriteItemIds = new ArrayList<>();
                    }
                    return loaded;
                }
            } catch (IOException | RuntimeException e) {
                DonutProfitClient.LOGGER.warn("Failed to read donutprofit.json, using defaults.", e);
            }
        }
        ModConfig defaults = new ModConfig();
        defaults.save();
        return defaults;
    }

    public void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(this, writer);
            }
        } catch (IOException e) {
            DonutProfitClient.LOGGER.warn("Failed to write donutprofit.json.", e);
        }
    }
}
