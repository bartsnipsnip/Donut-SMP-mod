package com.donutprofit.meta;

import com.donutprofit.config.ModConfig;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.OrderListing;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public final class SmeltingData {
    public static final String CHARCOAL_KEY = "minecraft:charcoal";
    public static final int ITEMS_PER_CHARCOAL = 8;

    private record SmeltDef(String category, String inputKey, Item inputItem, String outputKey, Item outputItem, double xp) {}

    private static final List<SmeltDef> RECIPES = List.of(
            // Ores & Raw Metals
            new SmeltDef("Ore", "minecraft:raw_iron", Items.RAW_IRON, "minecraft:iron_ingot", Items.IRON_INGOT, 0.7),
            new SmeltDef("Ore", "minecraft:raw_gold", Items.RAW_GOLD, "minecraft:gold_ingot", Items.GOLD_INGOT, 1.0),
            new SmeltDef("Ore", "minecraft:raw_copper", Items.RAW_COPPER, "minecraft:copper_ingot", Items.COPPER_INGOT, 0.7),
            new SmeltDef("Ore", "minecraft:ancient_debris", Items.ANCIENT_DEBRIS, "minecraft:netherite_scrap", Items.NETHERITE_SCRAP, 2.0),
            new SmeltDef("Ore", "minecraft:iron_ore", Items.IRON_ORE, "minecraft:iron_ingot", Items.IRON_INGOT, 0.7),
            new SmeltDef("Ore", "minecraft:deepslate_iron_ore", Items.DEEPSLATE_IRON_ORE, "minecraft:iron_ingot", Items.IRON_INGOT, 0.7),
            new SmeltDef("Ore", "minecraft:gold_ore", Items.GOLD_ORE, "minecraft:gold_ingot", Items.GOLD_INGOT, 1.0),
            new SmeltDef("Ore", "minecraft:deepslate_gold_ore", Items.DEEPSLATE_GOLD_ORE, "minecraft:gold_ingot", Items.GOLD_INGOT, 1.0),
            new SmeltDef("Ore", "minecraft:nether_gold_ore", Items.NETHER_GOLD_ORE, "minecraft:gold_ingot", Items.GOLD_INGOT, 1.0),
            new SmeltDef("Ore", "minecraft:copper_ore", Items.COPPER_ORE, "minecraft:copper_ingot", Items.COPPER_INGOT, 0.7),
            new SmeltDef("Ore", "minecraft:coal_ore", Items.COAL_ORE, "minecraft:coal", Items.COAL, 0.1),
            new SmeltDef("Ore", "minecraft:diamond_ore", Items.DIAMOND_ORE, "minecraft:diamond", Items.DIAMOND, 1.0),
            new SmeltDef("Ore", "minecraft:emerald_ore", Items.EMERALD_ORE, "minecraft:emerald", Items.EMERALD, 1.0),
            new SmeltDef("Ore", "minecraft:redstone_ore", Items.REDSTONE_ORE, "minecraft:redstone", Items.REDSTONE, 0.3),
            new SmeltDef("Ore", "minecraft:lapis_ore", Items.LAPIS_ORE, "minecraft:lapis_lazuli", Items.LAPIS_LAZULI, 0.2),
            new SmeltDef("Ore", "minecraft:nether_quartz_ore", Items.NETHER_QUARTZ_ORE, "minecraft:quartz", Items.QUARTZ, 0.2),

            // Stone, Glass & Building
            new SmeltDef("Block", "minecraft:sand", Items.SAND, "minecraft:glass", Items.GLASS, 0.1),
            new SmeltDef("Block", "minecraft:red_sand", Items.RED_SAND, "minecraft:glass", Items.GLASS, 0.1),
            new SmeltDef("Stone", "minecraft:cobblestone", Items.COBBLESTONE, "minecraft:stone", Items.STONE, 0.1),
            new SmeltDef("Stone", "minecraft:stone", Items.STONE, "minecraft:smooth_stone", Items.SMOOTH_STONE, 0.1),
            new SmeltDef("Stone", "minecraft:cobbled_deepslate", Items.COBBLED_DEEPSLATE, "minecraft:deepslate", Items.DEEPSLATE, 0.1),
            new SmeltDef("Stone", "minecraft:stone_bricks", Items.STONE_BRICKS, "minecraft:cracked_stone_bricks", Items.CRACKED_STONE_BRICKS, 0.1),
            new SmeltDef("Stone", "minecraft:deepslate_bricks", Items.DEEPSLATE_BRICKS, "minecraft:cracked_deepslate_bricks", Items.CRACKED_DEEPSLATE_BRICKS, 0.1),
            new SmeltDef("Stone", "minecraft:deepslate_tiles", Items.DEEPSLATE_TILES, "minecraft:cracked_deepslate_tiles", Items.CRACKED_DEEPSLATE_TILES, 0.1),
            new SmeltDef("Stone", "minecraft:nether_bricks", Items.NETHER_BRICKS, "minecraft:cracked_nether_bricks", Items.CRACKED_NETHER_BRICKS, 0.1),
            new SmeltDef("Stone", "minecraft:polished_blackstone_bricks", Items.POLISHED_BLACKSTONE_BRICKS, "minecraft:cracked_polished_blackstone_bricks", Items.CRACKED_POLISHED_BLACKSTONE_BRICKS, 0.1),
            new SmeltDef("Stone", "minecraft:sandstone", Items.SANDSTONE, "minecraft:smooth_sandstone", Items.SMOOTH_SANDSTONE, 0.1),
            new SmeltDef("Stone", "minecraft:red_sandstone", Items.RED_SANDSTONE, "minecraft:smooth_red_sandstone", Items.SMOOTH_RED_SANDSTONE, 0.1),
            new SmeltDef("Stone", "minecraft:quartz_block", Items.QUARTZ_BLOCK, "minecraft:smooth_quartz", Items.SMOOTH_QUARTZ, 0.1),
            new SmeltDef("Stone", "minecraft:basalt", Items.BASALT, "minecraft:smooth_basalt", Items.SMOOTH_BASALT, 0.1),
            new SmeltDef("Block", "minecraft:clay_ball", Items.CLAY_BALL, "minecraft:brick", Items.BRICK, 0.3),
            new SmeltDef("Block", "minecraft:clay", Items.CLAY, "minecraft:terracotta", Items.TERRACOTTA, 0.35),
            new SmeltDef("Block", "minecraft:netherrack", Items.NETHERRACK, "minecraft:nether_brick", Items.NETHER_BRICK, 0.1),
            new SmeltDef("Block", "minecraft:wet_sponge", Items.WET_SPONGE, "minecraft:sponge", Items.SPONGE, 0.15),

            // Logs -> Charcoal (Fuel!)
            new SmeltDef("Fuel", "minecraft:oak_log", Items.OAK_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:spruce_log", Items.SPRUCE_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:birch_log", Items.BIRCH_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:jungle_log", Items.JUNGLE_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:acacia_log", Items.ACACIA_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:dark_oak_log", Items.DARK_OAK_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:mangrove_log", Items.MANGROVE_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),
            new SmeltDef("Fuel", "minecraft:cherry_log", Items.CHERRY_LOG, CHARCOAL_KEY, Items.CHARCOAL, 0.15),

            // Foods
            new SmeltDef("Food", "minecraft:beef", Items.BEEF, "minecraft:cooked_beef", Items.COOKED_BEEF, 0.35),
            new SmeltDef("Food", "minecraft:porkchop", Items.PORKCHOP, "minecraft:cooked_porkchop", Items.COOKED_PORKCHOP, 0.35),
            new SmeltDef("Food", "minecraft:chicken", Items.CHICKEN, "minecraft:cooked_chicken", Items.COOKED_CHICKEN, 0.35),
            new SmeltDef("Food", "minecraft:mutton", Items.MUTTON, "minecraft:cooked_mutton", Items.COOKED_MUTTON, 0.35),
            new SmeltDef("Food", "minecraft:rabbit", Items.RABBIT, "minecraft:cooked_rabbit", Items.COOKED_RABBIT, 0.35),
            new SmeltDef("Food", "minecraft:cod", Items.COD, "minecraft:cooked_cod", Items.COOKED_COD, 0.35),
            new SmeltDef("Food", "minecraft:salmon", Items.SALMON, "minecraft:cooked_salmon", Items.COOKED_SALMON, 0.35),
            new SmeltDef("Food", "minecraft:potato", Items.POTATO, "minecraft:baked_potato", Items.BAKED_POTATO, 0.35),
            new SmeltDef("Food", "minecraft:kelp", Items.KELP, "minecraft:dried_kelp", Items.DRIED_KELP, 0.1),

            // Misc Dyes & Popped Chorus
            new SmeltDef("Misc", "minecraft:cactus", Items.CACTUS, "minecraft:green_dye", Items.GREEN_DYE, 1.0),
            new SmeltDef("Misc", "minecraft:sea_pickle", Items.SEA_PICKLE, "minecraft:lime_dye", Items.LIME_DYE, 0.1),
            new SmeltDef("Misc", "minecraft:chorus_fruit", Items.CHORUS_FRUIT, "minecraft:popped_chorus_fruit", Items.POPPED_CHORUS_FRUIT, 0.1)
    );

    private SmeltingData() {}

    public static double getCharcoalPrice(ItemPriceCache cache) {
        return cache.getIngredientUnitCostByKey(CHARCOAL_KEY).orElse(0.0);
    }

    public static List<MetaRow> compute(ModConfig config, ItemPriceCache cache) {
        double charcoalPrice = getCharcoalPrice(cache);
        double fuelPerItem = charcoalPrice / ITEMS_PER_CHARCOAL;
        List<MetaRow> rows = new ArrayList<>();

        for (SmeltDef s : RECIPES) {
            Optional<Double> inOpt = cache.getIngredientUnitCostByKey(s.inputKey);
            Optional<OrderListing> outOpt = cache.getBestValidOrderByKey(s.outputKey, config.minOrderVolume);
            if (outOpt.isEmpty()) {
                outOpt = cache.getHighestAnyVolumeByKey(s.outputKey);
            }

            boolean hasAll = inOpt.isPresent() && outOpt.isPresent();
            double inCost = inOpt.orElse(0.0);
            double cost = hasAll ? inCost + fuelPerItem : 0.0;
            double payout = outOpt.isPresent() ? outOpt.get().pricePerItem() : 0.0;
            double profit = hasAll ? payout - cost : 0.0;

            List<String> details = new ArrayList<>();
            details.add("Category: " + s.category + " (" + s.xp + " XP/item)");
            details.add("Input: 1x " + s.inputItem.getName().getString() + " (" + NumberFormatUtil.formatMoney(inCost) + ")");
            details.add("Fuel: Charcoal " + NumberFormatUtil.formatMoney(charcoalPrice) + " / 8 = " + NumberFormatUtil.formatMoney(fuelPerItem) + " per item");
            details.add("Total Cost: " + NumberFormatUtil.formatMoney(cost));
            if (outOpt.isPresent()) {
                details.add("Order Volume: " + NumberFormatUtil.formatInt(outOpt.get().remainingAmount()) + " req");
            }
            if (!hasAll) {
                details.add("Missing live /orders price for input or output.");
            }

            rows.add(new MetaRow(
                    s.outputItem.getName().getString(),
                    s.category + " · " + s.xp + " XP",
                    s.inputItem.getName().getString() + " + 1/8 Coal",
                    new ItemStack(s.outputItem),
                    new ItemStack(s.inputItem),
                    cost,
                    payout,
                    profit,
                    false,
                    hasAll,
                    details,
                    outOpt.map(OrderListing::remainingAmount).orElse(0)
            ));
        }

        rows.sort(Comparator
                .comparing(MetaRow::hasAllPrices).reversed()
                .thenComparing(Comparator.comparingDouble(MetaRow::profit).reversed()));
        return rows;
    }
}
