package com.donutprofit.model;

import com.donutprofit.DonutProfitClient;
import com.donutprofit.config.ModConfig;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.Identifier;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Type;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe, disk-persisted cache of passively observed DonutSMP /orders buy listings.
 * Always filters out orders below minOrderVolume (default 1,000) and automatically falls
 * back to the next highest valid buy order.
 */
public final class ItemPriceCache {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CACHE_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("donutprofit-cache.json");
    private static final Type CACHE_TYPE = new TypeToken<Map<String, List<OrderListing>>>() {}.getType();
    private static final int MAX_LISTINGS_PER_ITEM = 25;

    private final ModConfig config;
    private final Map<String, List<OrderListing>> listingsByItem = new ConcurrentHashMap<>();
    private volatile long version = 0L;

    private ItemPriceCache(ModConfig config) {
        this.config = config;
    }

    public static ItemPriceCache load(ModConfig config) {
        ItemPriceCache cache = new ItemPriceCache(config);
        if (Files.exists(CACHE_PATH)) {
            try (Reader reader = Files.newBufferedReader(CACHE_PATH)) {
                Map<String, List<OrderListing>> loaded = GSON.fromJson(reader, CACHE_TYPE);
                if (loaded != null) {
                    cache.listingsByItem.putAll(loaded);
                    cache.pruneExpired();
                }
            } catch (IOException | RuntimeException e) {
                DonutProfitClient.LOGGER.warn("Failed to load donutprofit-cache.json, starting empty.", e);
            }
        }
        return cache;
    }

    public synchronized void recordListings(List<OrderListing> observed) {
        if (observed.isEmpty()) {
            return;
        }
        pruneExpired();
        boolean changed = false;

        for (OrderListing incoming : observed) {
            List<OrderListing> bucket = listingsByItem.computeIfAbsent(
                    incoming.itemId(), k -> new ArrayList<>()
            );

            String fp = incoming.fingerprint();
            bucket.removeIf(existing -> existing.fingerprint().equals(fp));
            bucket.add(incoming);

            // Keep highest unit price first so fallback resolution is O(n) with tiny n
            bucket.sort(Comparator.comparingDouble(OrderListing::pricePerItem).reversed());
            if (bucket.size() > MAX_LISTINGS_PER_ITEM) {
                bucket.subList(MAX_LISTINGS_PER_ITEM, bucket.size()).clear();
            }
            changed = true;
        }

        if (changed) {
            version++;
            save();
        }
    }

    /**
     * Replaces all cached listings originating from a given source label (e.g. "donut.auction /orders")
     * while preserving listings captured from other sources (like the passive Orders GUI scanner).
     */
    public synchronized void replaceOrdersBySource(String sourceLabel, List<OrderListing> observed) {
        listingsByItem.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(listing -> sourceLabel.equals(listing.sourceLabel()));
            return entry.getValue().isEmpty();
        });

        for (OrderListing incoming : observed) {
            List<OrderListing> bucket = listingsByItem.computeIfAbsent(
                    incoming.itemId(), k -> new ArrayList<>()
            );
            String fp = incoming.fingerprint();
            bucket.removeIf(existing -> existing.fingerprint().equals(fp));
            bucket.add(incoming);
            bucket.sort(Comparator.comparingDouble(OrderListing::pricePerItem).reversed());
            if (bucket.size() > MAX_LISTINGS_PER_ITEM) {
                bucket.subList(MAX_LISTINGS_PER_ITEM, bucket.size()).clear();
            }
        }

        version++;
        save();
    }

    /**
     * Returns the highest-paying buy order requesting at least minVolume items.
     * Any higher-priced order with fewer than minVolume items is automatically skipped
     * in favor of the next highest valid order.
     */
    public Optional<OrderListing> getBestValidOrder(Identifier itemId, int minVolume) {
        return getBestValidOrderByKey(itemId.toString(), minVolume);
    }

    /** String-key overload supporting synthetic keys like "minecraft:enchanted_book[mending:1]". */
    public Optional<OrderListing> getBestValidOrderByKey(String cacheKey, int minVolume) {
        List<OrderListing> bucket = listingsByItem.get(cacheKey);
        if (bucket == null || bucket.isEmpty()) {
            return Optional.empty();
        }
        return bucket.stream()
                .filter(listing -> listing.meetsVolume(minVolume))
                .max(Comparator.comparingDouble(OrderListing::pricePerItem));
    }

    /** Returns the highest observed order regardless of quantity (for fallback diagnostics). */
    public Optional<OrderListing> getHighestAnyVolume(Identifier itemId) {
        return getHighestAnyVolumeByKey(itemId.toString());
    }

    public Optional<OrderListing> getHighestAnyVolumeByKey(String cacheKey) {
        List<OrderListing> bucket = listingsByItem.get(cacheKey);
        if (bucket == null || bucket.isEmpty()) {
            return Optional.empty();
        }
        return bucket.stream().max(Comparator.comparingDouble(OrderListing::pricePerItem));
    }

    /** Counts how many higher-priced orders were skipped because remainingAmount < minVolume. */
    public int countSkippedAbove(Identifier itemId, int minVolume, double selectedPrice) {
        return countSkippedAboveByKey(itemId.toString(), minVolume, selectedPrice);
    }

    public int countSkippedAboveByKey(String cacheKey, int minVolume, double selectedPrice) {
        List<OrderListing> bucket = listingsByItem.get(cacheKey);
        if (bucket == null || bucket.isEmpty()) {
            return 0;
        }
        return (int) bucket.stream()
                .filter(listing -> !listing.meetsVolume(minVolume) && listing.pricePerItem() > selectedPrice)
                .count();
    }

    /** Returns the cached ingredient unit cost based on config preference. */
    public Optional<Double> getIngredientUnitCost(Identifier itemId) {
        return getIngredientUnitCostByKey(itemId.toString());
    }

    public Optional<Double> getIngredientUnitCostByKey(String cacheKey) {
        if (config.strictVolumeForIngredients) {
            return getBestValidOrderByKey(cacheKey, config.minOrderVolume).map(OrderListing::pricePerItem);
        }
        Optional<OrderListing> valid = getBestValidOrderByKey(cacheKey, config.minOrderVolume);
        if (valid.isPresent()) {
            return valid.map(OrderListing::pricePerItem);
        }
        return getHighestAnyVolumeByKey(cacheKey).map(OrderListing::pricePerItem);
    }

    public List<OrderListing> getAllListings(Identifier itemId) {
        List<OrderListing> bucket = listingsByItem.get(itemId.toString());
        return bucket == null ? List.of() : List.copyOf(bucket);
    }

    public int getCachedItemCount() {
        return listingsByItem.size();
    }

    public int getTotalListingCount() {
        return listingsByItem.values().stream().mapToInt(List::size).sum();
    }

    public long getVersion() {
        return version;
    }

    public synchronized void clear() {
        listingsByItem.clear();
        version++;
        save();
    }

    public synchronized void pruneExpired() {
        long cutoff = System.currentTimeMillis() - (config.cacheTtlMinutes * 60_000L);
        listingsByItem.entrySet().removeIf(entry -> {
            entry.getValue().removeIf(listing -> listing.capturedAtMs() < cutoff);
            return entry.getValue().isEmpty();
        });
    }

    public synchronized void save() {
        try {
            Files.createDirectories(CACHE_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CACHE_PATH)) {
                GSON.toJson(listingsByItem, writer);
            }
        } catch (IOException e) {
            DonutProfitClient.LOGGER.warn("Failed to save donutprofit-cache.json.", e);
        }
    }
}
