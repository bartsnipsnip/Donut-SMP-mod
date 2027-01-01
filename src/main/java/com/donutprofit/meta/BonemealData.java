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

public final class BonemealData {
    public static final String BONEMEAL_KEY = "minecraft:bone_meal";
    public static final String BONE_KEY = "minecraft:bone";
    public static final String BONE_BLOCK_KEY = "minecraft:bone_block";

    /** Crafting source used to obtain Bone Meal: direct (1:1), Bones (1:3), or Bone Blocks (1:9). */
    public enum Source {
        BONE_MEAL("Bone Meal", "Bone Meal", BONEMEAL_KEY, 1.0, Items.BONE_MEAL),
        BONE("Bones", "Bones (÷3)", BONE_KEY, 3.0, Items.BONE),
        BONE_BLOCK("Bone Blocks", "Bone Blocks (÷9)", BONE_BLOCK_KEY, 9.0, Items.BONE_BLOCK);

        private final String displayName;
        private final String buttonLabel;
        private final String cacheKey;
        private final double yieldPerItem;
        private final Item icon;

        Source(String displayName, String buttonLabel, String cacheKey, double yieldPerItem, Item icon) {
            this.displayName = displayName;
            this.buttonLabel = buttonLabel;
            this.cacheKey = cacheKey;
            this.yieldPerItem = yieldPerItem;
            this.icon = icon;
        }

        public String displayName() { return displayName; }
        public String buttonLabel() { return buttonLabel; }
        public String cacheKey() { return cacheKey; }
        public double yieldPerItem() { return yieldPerItem; }
        public Item icon() { return icon; }

        public Source next() {
            Source[] values = values();
            return values[(ordinal() + 1) % values.length];
        }
    }

    private record BmDef(
            String category,
            String farmName,
            Item icon,
            String outputKey,
            Item outputItem,
            double avgYieldPerBonemeal,
            String note
    ) {}

    private static final List<BmDef> FARMS = List.of(
            new BmDef("Block", "Moss Block", Items.MOSS_BLOCK, "minecraft:moss_carpet", Items.MOSS_CARPET, 6.5, "Spreads carpet + moss + seeds"),
            new BmDef("Block", "Moss -> Moss Block", Items.MOSS_BLOCK, "minecraft:moss_block", Items.MOSS_BLOCK, 3.2, "Avg moss blocks gained per BM"),
            new BmDef("Plant", "Bamboo", Items.BAMBOO, "minecraft:bamboo", Items.BAMBOO, 1.5, "Grows 1-2 blocks per BM"),
            new BmDef("Plant", "Kelp", Items.KELP, "minecraft:kelp", Items.KELP, 1.0, "1 kelp grown per BM"),
            new BmDef("Plant", "Sea Pickle", Items.SEA_PICKLE, "minecraft:sea_pickle", Items.SEA_PICKLE, 2.5, "On live coral block"),
            new BmDef("Plant", "Glow Berries", Items.GLOW_BERRIES, "minecraft:glow_berries", Items.GLOW_BERRIES, 1.0, "Cave vine guaranteed 1 berry"),
            new BmDef("Crop", "Sweet Berries", Items.SWEET_BERRIES, "minecraft:sweet_berries", Items.SWEET_BERRIES, 2.0, "Avg ~2 berries per BM"),
            new BmDef("Crop", "Wheat", Items.WHEAT, "minecraft:wheat", Items.WHEAT, 0.5, "Avg ~2 BM to fully grow"),
            new BmDef("Crop", "Carrots", Items.CARROT, "minecraft:carrot", Items.CARROT, 1.35, "Avg ~2.7 extra per ~2 BM"),
            new BmDef("Crop", "Potatoes", Items.POTATO, "minecraft:potato", Items.POTATO, 1.4, "Avg ~2.8 extra per ~2 BM"),
            new BmDef("Crop", "Beetroots", Items.BEETROOT, "minecraft:beetroot", Items.BEETROOT, 0.5, "1 drop per ~2 BM"),
            new BmDef("Crop", "Cocoa Beans", Items.COCOA_BEANS, "minecraft:cocoa_beans", Items.COCOA_BEANS, 1.5, "2 stages -> 3 beans"),
            new BmDef("Plant", "Big Dripleaf", Items.BIG_DRIPLEAF, "minecraft:big_dripleaf", Items.BIG_DRIPLEAF, 1.0, "1 leaf block per BM"),
            new BmDef("Plant", "Glow Lichen", Items.GLOW_LICHEN, "minecraft:glow_lichen", Items.GLOW_LICHEN, 1.0, "Spreads to adjacent face"),
            new BmDef("Plant", "Pink Petals", Items.PINK_PETALS, "minecraft:pink_petals", Items.PINK_PETALS, 1.0, "Adds 1 petal layer/item"),
            new BmDef("Plant", "Weeping Vines", Items.WEEPING_VINES, "minecraft:weeping_vines", Items.WEEPING_VINES, 1.5, "Extends vine downward"),
            new BmDef("Plant", "Twisting Vines", Items.TWISTING_VINES, "minecraft:twisting_vines", Items.TWISTING_VINES, 1.5, "Extends vine upward"),
            new BmDef("Plant", "Sunflower", Items.SUNFLOWER, "minecraft:sunflower", Items.SUNFLOWER, 1.0, "Guaranteed 1:1 duplicate"),
            new BmDef("Plant", "Lilac", Items.LILAC, "minecraft:lilac", Items.LILAC, 1.0, "Guaranteed 1:1 duplicate"),
            new BmDef("Plant", "Rose Bush", Items.ROSE_BUSH, "minecraft:rose_bush", Items.ROSE_BUSH, 1.0, "Guaranteed 1:1 duplicate"),
            new BmDef("Plant", "Peony", Items.PEONY, "minecraft:peony", Items.PEONY, 1.0, "Guaranteed 1:1 duplicate"),
            new BmDef("Tree", "Oak Sapling", Items.OAK_SAPLING, "minecraft:oak_log", Items.OAK_LOG, 2.5, "Avg ~5 logs per ~2 BM"),
            new BmDef("Tree", "Birch Sapling", Items.BIRCH_SAPLING, "minecraft:birch_log", Items.BIRCH_LOG, 2.5, "Avg ~5 logs per ~2 BM"),
            new BmDef("Tree", "Spruce Sapling", Items.SPRUCE_SAPLING, "minecraft:spruce_log", Items.SPRUCE_LOG, 3.0, "Tall spruce logs yield"),
            new BmDef("Tree", "Jungle Sapling", Items.JUNGLE_SAPLING, "minecraft:jungle_log", Items.JUNGLE_LOG, 2.5, "2x2 giant trees higher"),
            new BmDef("Tree", "Acacia Sapling", Items.ACACIA_SAPLING, "minecraft:acacia_log", Items.ACACIA_LOG, 2.5, "Avg ~5 logs per ~2 BM"),
            new BmDef("Tree", "Cherry Sapling", Items.CHERRY_SAPLING, "minecraft:cherry_log", Items.CHERRY_LOG, 3.0, "Large canopy logs"),
            new BmDef("Tree", "Azalea -> Moss/Log", Items.AZALEA, "minecraft:oak_log", Items.OAK_LOG, 2.2, "Avg logs per ~2.5 BM"),
            new BmDef("Nether", "Crimson Fungus", Items.CRIMSON_FUNGUS, "minecraft:crimson_stem", Items.CRIMSON_STEM, 3.5, "Huge fungus stems"),
            new BmDef("Nether", "Warped Fungus", Items.WARPED_FUNGUS, "minecraft:warped_stem", Items.WARPED_STEM, 3.5, "Huge fungus stems"),
            new BmDef("Plant", "Brown Mushroom", Items.BROWN_MUSHROOM, "minecraft:brown_mushroom_block", Items.BROWN_MUSHROOM_BLOCK, 5.0, "Requires Silk Touch"),
            new BmDef("Plant", "Red Mushroom", Items.RED_MUSHROOM, "minecraft:red_mushroom_block", Items.RED_MUSHROOM_BLOCK, 5.0, "Requires Silk Touch")
    );

    private BonemealData() {}

    public static double getBoneMealPrice(ItemPriceCache cache) {
        return getEffectiveBoneMealPrice(cache, Source.BONE_MEAL);
    }

    public static double getRawSourcePrice(ItemPriceCache cache, Source source) {
        return cache.getIngredientUnitCostByKey(source.cacheKey()).orElse(0.0);
    }

    public static double getEffectiveBoneMealPrice(ItemPriceCache cache, Source source) {
        double raw = getRawSourcePrice(cache, source);
        return raw > 0.0 ? raw / source.yieldPerItem() : 0.0;
    }

    public static List<MetaRow> compute(ModConfig config, ItemPriceCache cache) {
        return compute(config, cache, Source.BONE_MEAL);
    }

    public static List<MetaRow> compute(ModConfig config, ItemPriceCache cache, Source source) {
        double rawSourcePrice = getRawSourcePrice(cache, source);
        double boneMealPrice = rawSourcePrice > 0.0 ? rawSourcePrice / source.yieldPerItem() : 0.0;
        List<MetaRow> rows = new ArrayList<>();

        for (BmDef f : FARMS) {
            Optional<OrderListing> outOpt = cache.getBestValidOrderByKey(f.outputKey, config.minOrderVolume);
            if (outOpt.isEmpty()) {
                outOpt = cache.getHighestAnyVolumeByKey(f.outputKey);
            }

            boolean hasAll = boneMealPrice > 0.0 && outOpt.isPresent();
            double cropPrice = outOpt.isPresent() ? outOpt.get().pricePerItem() : 0.0;
            double payoutPerBm = cropPrice * f.avgYieldPerBonemeal;
            double profitPerBm = hasAll ? payoutPerBm - boneMealPrice : 0.0;

            List<String> details = new ArrayList<>();
            details.add("Category: " + f.category);
            details.add("Avg Yield per Bone Meal: " + f.avgYieldPerBonemeal + "x " + f.outputItem.getName().getString());
            details.add("Bone Meal Source: " + source.displayName()
                    + (source.yieldPerItem() > 1.0 ? " (1 crafts into " + (int) source.yieldPerItem() + " Bone Meal)" : " (direct /orders)"));
            if (source.yieldPerItem() > 1.0) {
                details.add(source.displayName() + " Order Price: " + NumberFormatUtil.formatMoney(rawSourcePrice));
            }
            details.add("Effective Bone Meal Cost: " + NumberFormatUtil.formatMoney(boneMealPrice));
            details.add("Crop Price (each): " + NumberFormatUtil.formatMoney(cropPrice));
            details.add("Value per Bone Meal: " + NumberFormatUtil.formatMoney(payoutPerBm));
            details.add("Note: " + f.note);
            if (outOpt.isPresent()) {
                details.add("Order Volume: " + NumberFormatUtil.formatInt(outOpt.get().remainingAmount()) + " req");
            }
            if (!hasAll) {
                details.add("Missing live /orders price for " + source.displayName() + " or output.");
            }

            rows.add(new MetaRow(
                    f.farmName,
                    f.category + " · " + f.avgYieldPerBonemeal + "x/BM",
                    "Crop: " + NumberFormatUtil.formatMoneyCompact(cropPrice),
                    new ItemStack(f.outputItem),
                    new ItemStack(source.icon()),
                    boneMealPrice,
                    payoutPerBm,
                    profitPerBm,
                    false,
                    hasAll,
                    details,
                    outOpt.map(o -> (int) (o.remainingAmount() / f.avgYieldPerBonemeal)).orElse(0)
            ));
        }

        rows.sort(Comparator
                .comparing(MetaRow::hasAllPrices).reversed()
                .thenComparing(Comparator.comparingDouble(MetaRow::profit).reversed()));
        return rows;
    }
}
