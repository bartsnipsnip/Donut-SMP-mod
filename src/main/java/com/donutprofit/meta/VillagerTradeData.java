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

/**
 * Full catalog of vanilla Minecraft villager trades across all 13 professions,
 * including individual enchanted books keyed to donut.auction's live /orders data.
 *
 * Single-cure formula (Minecraft 1.20.2+):
 *   Reputation = +20 major_positive (x5) + 25 minor_positive = +125
 *   Discount   = floor(125 * priceMultiplier)  =>  0.05 -> 6 off, 0.2 -> 25 off (min 1)
 */
public final class VillagerTradeData {
    private static final String EMERALD_KEY = "minecraft:emerald";
    private static final String BOOK_KEY = "minecraft:book";

    private record TradeDef(
            String profession,
            String displayName,
            String inputKey,
            Item inputIcon,
            int baseInputCount,
            String extraKey,
            int extraCount,
            String outputKey,
            Item outputIcon,
            int outputCount,
            double priceMultiplier,
            boolean isEnchantedBook,
            String note
    ) {}

    private static final List<TradeDef> TRADES = List.of(
            // --- LIBRARIAN: ENCHANTED BOOKS (0.2 multiplier => -25 emeralds on 1x cure) ---
            book("Mending I", "mending:1", 24, "10-38 base (treasure)"),
            book("Unbreaking III", "unbreaking:3", 28, "11-45 base"),
            book("Efficiency V", "efficiency:5", 40, "17-64 base"),
            book("Protection IV", "protection:4", 36, "14-58 base"),
            book("Fire Protection IV", "fire_protection:4", 36, "14-58 base"),
            book("Blast Protection IV", "blast_protection:4", 36, "14-58 base"),
            book("Projectile Prot IV", "projectile_protection:4", 36, "14-58 base"),
            book("Feather Falling IV", "feather_falling:4", 36, "14-58 base"),
            book("Thorns III", "thorns:3", 28, "11-45 base"),
            book("Respiration III", "respiration:3", 28, "11-45 base"),
            book("Aqua Affinity I", "aqua_affinity:1", 12, "5-19 base"),
            book("Depth Strider III", "depth_strider:3", 28, "11-45 base"),
            book("Frost Walker II", "frost_walker:2", 40, "16-64 base (treasure)"),
            book("Sharpness V", "sharpness:5", 40, "17-64 base"),
            book("Smite V", "smite:5", 40, "17-64 base"),
            book("Bane of Arthropods V", "bane_of_arthropods:5", 40, "17-64 base"),
            book("Knockback II", "knockback:2", 20, "8-32 base"),
            book("Fire Aspect II", "fire_aspect:2", 20, "8-32 base"),
            book("Looting III", "looting:3", 28, "11-45 base"),
            book("Sweeping Edge III", "sweeping_edge:3", 28, "11-45 base"),
            book("Silk Touch I", "silk_touch:1", 12, "5-19 base"),
            book("Fortune III", "fortune:3", 28, "11-45 base"),
            book("Power V", "power:5", 40, "17-64 base"),
            book("Punch II", "punch:2", 20, "8-32 base"),
            book("Flame I", "flame:1", 12, "5-19 base"),
            book("Infinity I", "infinity:1", 12, "5-19 base"),
            book("Luck of the Sea III", "luck_of_the_sea:3", 28, "11-45 base"),
            book("Lure III", "lure:3", 28, "11-45 base"),
            book("Loyalty III", "loyalty:3", 28, "11-45 base"),
            book("Impaling V", "impaling:5", 40, "17-64 base"),
            book("Riptide III", "riptide:3", 28, "11-45 base"),
            book("Channeling I", "channeling:1", 12, "5-19 base"),
            book("Multishot I", "multishot:1", 12, "5-19 base"),
            book("Quick Charge III", "quick_charge:3", 28, "11-45 base"),
            book("Piercing IV", "piercing:4", 36, "14-58 base"),
            book("Curse of Vanishing", "vanishing_curse:1", 24, "10-38 base (treasure)"),
            book("Curse of Binding", "binding_curse:1", 24, "10-38 base (treasure)"),

            // --- LIBRARIAN (standard) ---
            sell("Librarian", "Paper -> Emerald", "minecraft:paper", Items.PAPER, 24, 1, 0.05),
            sell("Librarian", "Book -> Emerald", BOOK_KEY, Items.BOOK, 4, 1, 0.05),
            sell("Librarian", "Ink Sac -> Emerald", "minecraft:ink_sac", Items.INK_SAC, 5, 1, 0.05),
            sell("Librarian", "Book & Quill -> Em", "minecraft:writable_book", Items.WRITABLE_BOOK, 2, 1, 0.05),
            buy("Librarian", "Bookshelf", 9, "minecraft:bookshelf", Items.BOOKSHELF, 1, 0.05),
            buy("Librarian", "Lantern", 1, "minecraft:lantern", Items.LANTERN, 1, 0.05),
            buy("Librarian", "Glass (x4)", 1, "minecraft:glass", Items.GLASS, 4, 0.05),
            buy("Librarian", "Clock", 5, "minecraft:clock", Items.CLOCK, 1, 0.05),
            buy("Librarian", "Compass", 4, "minecraft:compass", Items.COMPASS, 1, 0.05),
            buy("Librarian", "Name Tag", 20, "minecraft:name_tag", Items.NAME_TAG, 1, 0.05),

            // --- FLETCHER ---
            sell("Fletcher", "Stick -> Emerald", "minecraft:stick", Items.STICK, 32, 1, 0.05),
            sell("Fletcher", "Flint -> Emerald", "minecraft:flint", Items.FLINT, 26, 1, 0.05),
            sell("Fletcher", "String -> Emerald", "minecraft:string", Items.STRING, 14, 1, 0.05),
            sell("Fletcher", "Feather -> Emerald", "minecraft:feather", Items.FEATHER, 24, 1, 0.05),
            sell("Fletcher", "Tripwire Hook -> Em", "minecraft:tripwire_hook", Items.TRIPWIRE_HOOK, 8, 1, 0.05),
            buy("Fletcher", "Arrow (x16)", 1, "minecraft:arrow", Items.ARROW, 16, 0.05),
            buy("Fletcher", "Bow", 2, "minecraft:bow", Items.BOW, 1, 0.05),
            buy("Fletcher", "Crossbow", 3, "minecraft:crossbow", Items.CROSSBOW, 1, 0.05),

            // --- FARMER ---
            sell("Farmer", "Wheat -> Emerald", "minecraft:wheat", Items.WHEAT, 20, 1, 0.05),
            sell("Farmer", "Potato -> Emerald", "minecraft:potato", Items.POTATO, 26, 1, 0.05),
            sell("Farmer", "Carrot -> Emerald", "minecraft:carrot", Items.CARROT, 22, 1, 0.05),
            sell("Farmer", "Beetroot -> Emerald", "minecraft:beetroot", Items.BEETROOT, 15, 1, 0.05),
            sell("Farmer", "Pumpkin -> Emerald", "minecraft:pumpkin", Items.PUMPKIN, 6, 1, 0.05),
            sell("Farmer", "Melon -> Emerald", "minecraft:melon", Items.MELON, 4, 1, 0.05),
            buy("Farmer", "Bread (x6)", 1, "minecraft:bread", Items.BREAD, 6, 0.05),
            buy("Farmer", "Pumpkin Pie (x4)", 1, "minecraft:pumpkin_pie", Items.PUMPKIN_PIE, 4, 0.05),
            buy("Farmer", "Apple (x4)", 1, "minecraft:apple", Items.APPLE, 4, 0.05),
            buy("Farmer", "Cookie (x18)", 3, "minecraft:cookie", Items.COOKIE, 18, 0.05),
            buy("Farmer", "Cake", 1, "minecraft:cake", Items.CAKE, 1, 0.05),
            buy("Farmer", "Golden Carrot (x3)", 3, "minecraft:golden_carrot", Items.GOLDEN_CARROT, 3, 0.05),
            buy("Farmer", "Glistering Melon (x3)", 4, "minecraft:glistering_melon_slice", Items.GLISTERING_MELON_SLICE, 3, 0.05),

            // --- CLERIC ---
            sell("Cleric", "Rotten Flesh -> Em", "minecraft:rotten_flesh", Items.ROTTEN_FLESH, 32, 1, 0.05),
            sell("Cleric", "Gold Ingot -> Em", "minecraft:gold_ingot", Items.GOLD_INGOT, 3, 1, 0.05),
            sell("Cleric", "Rabbit Foot -> Em", "minecraft:rabbit_foot", Items.RABBIT_FOOT, 2, 1, 0.05),
            sell("Cleric", "Turtle Scute -> Em", "minecraft:turtle_scute", Items.TURTLE_SCUTE, 4, 1, 0.05),
            sell("Cleric", "Glass Bottle -> Em", "minecraft:glass_bottle", Items.GLASS_BOTTLE, 9, 1, 0.05),
            sell("Cleric", "Nether Wart -> Em", "minecraft:nether_wart", Items.NETHER_WART, 22, 1, 0.05),
            buy("Cleric", "Redstone Dust (x2)", 1, "minecraft:redstone", Items.REDSTONE, 2, 0.05),
            buy("Cleric", "Lapis Lazuli", 1, "minecraft:lapis_lazuli", Items.LAPIS_LAZULI, 1, 0.05),
            buy("Cleric", "Glowstone", 4, "minecraft:glowstone", Items.GLOWSTONE, 1, 0.05),
            buy("Cleric", "Ender Pearl", 5, "minecraft:ender_pearl", Items.ENDER_PEARL, 1, 0.05),
            buy("Cleric", "Bottle o' Enchanting", 3, "minecraft:experience_bottle", Items.EXPERIENCE_BOTTLE, 1, 0.05),

            // --- ARMORER ---
            sell("Armorer", "Coal -> Emerald", "minecraft:coal", Items.COAL, 15, 1, 0.05),
            sell("Armorer", "Iron Ingot -> Em", "minecraft:iron_ingot", Items.IRON_INGOT, 4, 1, 0.05),
            sell("Armorer", "Lava Bucket -> Em", "minecraft:lava_bucket", Items.LAVA_BUCKET, 1, 1, 0.05),
            sell("Armorer", "Diamond -> Emerald", "minecraft:diamond", Items.DIAMOND, 1, 1, 0.05),
            buy("Armorer", "Iron Helmet", 5, "minecraft:iron_helmet", Items.IRON_HELMET, 1, 0.05),
            buy("Armorer", "Iron Chestplate", 9, "minecraft:iron_chestplate", Items.IRON_CHESTPLATE, 1, 0.05),
            buy("Armorer", "Iron Leggings", 7, "minecraft:iron_leggings", Items.IRON_LEGGINGS, 1, 0.05),
            buy("Armorer", "Iron Boots", 4, "minecraft:iron_boots", Items.IRON_BOOTS, 1, 0.05),
            buy("Armorer", "Shield", 5, "minecraft:shield", Items.SHIELD, 1, 0.05),
            buy("Armorer", "Diamond Chestplate", 27, "minecraft:diamond_chestplate", Items.DIAMOND_CHESTPLATE, 1, 0.2),
            buy("Armorer", "Diamond Leggings", 25, "minecraft:diamond_leggings", Items.DIAMOND_LEGGINGS, 1, 0.2),
            buy("Armorer", "Diamond Helmet", 17, "minecraft:diamond_helmet", Items.DIAMOND_HELMET, 1, 0.2),
            buy("Armorer", "Diamond Boots", 15, "minecraft:diamond_boots", Items.DIAMOND_BOOTS, 1, 0.2),

            // --- TOOLSMITH ---
            sell("Toolsmith", "Coal -> Emerald", "minecraft:coal", Items.COAL, 15, 1, 0.05),
            sell("Toolsmith", "Iron Ingot -> Em", "minecraft:iron_ingot", Items.IRON_INGOT, 4, 1, 0.05),
            sell("Toolsmith", "Flint -> Emerald", "minecraft:flint", Items.FLINT, 30, 1, 0.05),
            sell("Toolsmith", "Diamond -> Emerald", "minecraft:diamond", Items.DIAMOND, 1, 1, 0.05),
            buy("Toolsmith", "Bell", 36, "minecraft:bell", Items.BELL, 1, 0.2),
            buy("Toolsmith", "Diamond Pickaxe", 25, "minecraft:diamond_pickaxe", Items.DIAMOND_PICKAXE, 1, 0.2),
            buy("Toolsmith", "Diamond Axe", 19, "minecraft:diamond_axe", Items.DIAMOND_AXE, 1, 0.2),
            buy("Toolsmith", "Diamond Shovel", 12, "minecraft:diamond_shovel", Items.DIAMOND_SHOVEL, 1, 0.2),
            buy("Toolsmith", "Diamond Hoe", 4, "minecraft:diamond_hoe", Items.DIAMOND_HOE, 1, 0.05),

            // --- WEAPONSMITH ---
            sell("Weaponsmith", "Coal -> Emerald", "minecraft:coal", Items.COAL, 15, 1, 0.05),
            sell("Weaponsmith", "Iron Ingot -> Em", "minecraft:iron_ingot", Items.IRON_INGOT, 4, 1, 0.05),
            sell("Weaponsmith", "Flint -> Emerald", "minecraft:flint", Items.FLINT, 24, 1, 0.05),
            sell("Weaponsmith", "Diamond -> Emerald", "minecraft:diamond", Items.DIAMOND, 1, 1, 0.05),
            buy("Weaponsmith", "Iron Sword", 9, "minecraft:iron_sword", Items.IRON_SWORD, 1, 0.2),
            buy("Weaponsmith", "Bell", 36, "minecraft:bell", Items.BELL, 1, 0.2),
            buy("Weaponsmith", "Diamond Axe", 19, "minecraft:diamond_axe", Items.DIAMOND_AXE, 1, 0.2),
            buy("Weaponsmith", "Diamond Sword", 20, "minecraft:diamond_sword", Items.DIAMOND_SWORD, 1, 0.2),

            // --- MASON ---
            sell("Mason", "Clay Ball -> Emerald", "minecraft:clay_ball", Items.CLAY_BALL, 10, 1, 0.05),
            sell("Mason", "Stone -> Emerald", "minecraft:stone", Items.STONE, 20, 1, 0.05),
            sell("Mason", "Granite -> Emerald", "minecraft:granite", Items.GRANITE, 16, 1, 0.05),
            sell("Mason", "Andesite -> Emerald", "minecraft:andesite", Items.ANDESITE, 16, 1, 0.05),
            sell("Mason", "Diorite -> Emerald", "minecraft:diorite", Items.DIORITE, 16, 1, 0.05),
            sell("Mason", "Nether Quartz -> Em", "minecraft:quartz", Items.QUARTZ, 12, 1, 0.05),
            buy("Mason", "Brick (x10)", 1, "minecraft:brick", Items.BRICK, 10, 0.05),
            buy("Mason", "Chiseled Stone (x4)", 1, "minecraft:chiseled_stone_bricks", Items.CHISELED_STONE_BRICKS, 4, 0.05),
            buy("Mason", "Dripstone Block (x4)", 1, "minecraft:dripstone_block", Items.DRIPSTONE_BLOCK, 4, 0.05),
            buy("Mason", "Terracotta", 1, "minecraft:terracotta", Items.TERRACOTTA, 1, 0.05),
            buy("Mason", "Quartz Block", 1, "minecraft:quartz_block", Items.QUARTZ_BLOCK, 1, 0.05),
            buy("Mason", "Quartz Pillar", 1, "minecraft:quartz_pillar", Items.QUARTZ_PILLAR, 1, 0.05),

            // --- CARTOGRAPHER ---
            sell("Cartographer", "Paper -> Emerald", "minecraft:paper", Items.PAPER, 24, 1, 0.05),
            sell("Cartographer", "Glass Pane -> Em", "minecraft:glass_pane", Items.GLASS_PANE, 11, 1, 0.05),
            sell("Cartographer", "Compass -> Emerald", "minecraft:compass", Items.COMPASS, 1, 1, 0.05),
            buy("Cartographer", "Empty Map", 7, "minecraft:map", Items.MAP, 1, 0.05),
            buy("Cartographer", "Item Frame", 7, "minecraft:item_frame", Items.ITEM_FRAME, 1, 0.05),

            // --- BUTCHER ---
            sell("Butcher", "Raw Chicken -> Em", "minecraft:chicken", Items.CHICKEN, 14, 1, 0.05),
            sell("Butcher", "Raw Porkchop -> Em", "minecraft:porkchop", Items.PORKCHOP, 7, 1, 0.05),
            sell("Butcher", "Raw Rabbit -> Em", "minecraft:rabbit", Items.RABBIT, 4, 1, 0.05),
            sell("Butcher", "Coal -> Emerald", "minecraft:coal", Items.COAL, 15, 1, 0.05),
            sell("Butcher", "Raw Mutton -> Em", "minecraft:mutton", Items.MUTTON, 7, 1, 0.05),
            sell("Butcher", "Raw Beef -> Emerald", "minecraft:beef", Items.BEEF, 10, 1, 0.05),
            sell("Butcher", "Dried Kelp Block -> Em", "minecraft:dried_kelp_block", Items.DRIED_KELP_BLOCK, 10, 1, 0.05),
            sell("Butcher", "Sweet Berries -> Em", "minecraft:sweet_berries", Items.SWEET_BERRIES, 10, 1, 0.05),
            buy("Butcher", "Rabbit Stew", 1, "minecraft:rabbit_stew", Items.RABBIT_STEW, 1, 0.05),
            buy("Butcher", "Cooked Porkchop (x5)", 1, "minecraft:cooked_porkchop", Items.COOKED_PORKCHOP, 5, 0.05),
            buy("Butcher", "Cooked Chicken (x8)", 1, "minecraft:cooked_chicken", Items.COOKED_CHICKEN, 8, 0.05),

            // --- FISHERMAN ---
            sell("Fisherman", "String -> Emerald", "minecraft:string", Items.STRING, 20, 1, 0.05),
            sell("Fisherman", "Coal -> Emerald", "minecraft:coal", Items.COAL, 10, 1, 0.05),
            sell("Fisherman", "Raw Cod -> Emerald", "minecraft:cod", Items.COD, 15, 1, 0.05),
            sell("Fisherman", "Raw Salmon -> Em", "minecraft:salmon", Items.SALMON, 13, 1, 0.05),
            sell("Fisherman", "Tropical Fish -> Em", "minecraft:tropical_fish", Items.TROPICAL_FISH, 6, 1, 0.05),
            sell("Fisherman", "Pufferfish -> Em", "minecraft:pufferfish", Items.PUFFERFISH, 4, 1, 0.05),
            buy("Fisherman", "Cooked Cod (x6)", 1, "minecraft:cooked_cod", Items.COOKED_COD, 6, 0.05),
            buy("Fisherman", "Cooked Salmon (x6)", 1, "minecraft:cooked_salmon", Items.COOKED_SALMON, 6, 0.05),
            buy("Fisherman", "Campfire", 2, "minecraft:campfire", Items.CAMPFIRE, 1, 0.05),

            // --- LEATHERWORKER ---
            sell("Leatherworker", "Leather -> Emerald", "minecraft:leather", Items.LEATHER, 6, 1, 0.05),
            sell("Leatherworker", "Rabbit Hide -> Em", "minecraft:rabbit_hide", Items.RABBIT_HIDE, 9, 1, 0.05),
            sell("Leatherworker", "Flint -> Emerald", "minecraft:flint", Items.FLINT, 26, 1, 0.05),
            buy("Leatherworker", "Saddle", 6, "minecraft:saddle", Items.SADDLE, 1, 0.05),
            buy("Leatherworker", "Leather Horse Armor", 6, "minecraft:leather_horse_armor", Items.LEATHER_HORSE_ARMOR, 1, 0.05),

            // --- SHEPHERD ---
            sell("Shepherd", "White Wool -> Em", "minecraft:white_wool", Items.WHITE_WOOL, 18, 1, 0.05),
            sell("Shepherd", "Black Wool -> Em", "minecraft:black_wool", Items.BLACK_WOOL, 18, 1, 0.05),
            sell("Shepherd", "White Dye -> Em", "minecraft:white_dye", Items.WHITE_DYE, 12, 1, 0.05),
            buy("Shepherd", "Shears", 2, "minecraft:shears", Items.SHEARS, 1, 0.05),
            buy("Shepherd", "Painting (x3)", 2, "minecraft:painting", Items.PAINTING, 3, 0.05)
    );

    private VillagerTradeData() {}

    private static TradeDef book(String name, String enchantKey, int baseEmeralds, String note) {
        return new TradeDef(
                "Librarian",
                name,
                EMERALD_KEY,
                Items.EMERALD,
                baseEmeralds,
                BOOK_KEY,
                1,
                "minecraft:enchanted_book[" + enchantKey + "]",
                Items.ENCHANTED_BOOK,
                1,
                0.2,
                true,
                note
        );
    }

    private static TradeDef sell(String prof, String name, String inputKey, Item inputIcon, int count, int emeraldsOut, double mult) {
        return new TradeDef(prof, name, inputKey, inputIcon, count, null, 0, EMERALD_KEY, Items.EMERALD, emeraldsOut, mult, false, "Sell to villager");
    }

    private static TradeDef buy(String prof, String name, int emeraldsIn, String outputKey, Item outputIcon, int outCount, double mult) {
        return new TradeDef(prof, name, EMERALD_KEY, Items.EMERALD, emeraldsIn, null, 0, outputKey, outputIcon, outCount, mult, false, "Buy from villager");
    }

    private record ResolvedCost(double unitCost, String source) {}

    /**
     * Resolves an ingredient's live /orders unit price.
     * DonutSMP /orders often has zero active buy orders for plain minecraft:book, so books
     * fall back to their live crafting cost (3x Paper + 1x Leather, using Sugar Cane if needed)
     * or Bookshelf / 3. Emeralds fall back to Block of Emerald / 9 if ever missing.
     */
    private static Optional<ResolvedCost> resolveIngredientCost(ItemPriceCache cache, String key) {
        Optional<Double> direct = cache.getIngredientUnitCostByKey(key);
        if (direct.isPresent()) {
            return Optional.of(new ResolvedCost(direct.get(), "direct /orders"));
        }
        if (BOOK_KEY.equals(key)) {
            Optional<Double> paperOpt = cache.getIngredientUnitCostByKey("minecraft:paper");
            String paperLabel = "Paper";
            if (paperOpt.isEmpty()) {
                paperOpt = cache.getIngredientUnitCostByKey("minecraft:sugar_cane");
                paperLabel = "Sugar Cane";
            }
            Optional<Double> leatherOpt = cache.getIngredientUnitCostByKey("minecraft:leather");
            if (paperOpt.isPresent() && leatherOpt.isPresent()) {
                double craftedBook = (paperOpt.get() * 3.0) + leatherOpt.get();
                return Optional.of(new ResolvedCost(craftedBook, "crafted: 3x " + paperLabel + " + 1x Leather"));
            }
            Optional<Double> bookshelfOpt = cache.getIngredientUnitCostByKey("minecraft:bookshelf");
            if (bookshelfOpt.isPresent()) {
                return Optional.of(new ResolvedCost(bookshelfOpt.get() / 3.0, "Bookshelf / 3"));
            }
        }
        if (EMERALD_KEY.equals(key)) {
            Optional<Double> blockOpt = cache.getIngredientUnitCostByKey("minecraft:emerald_block");
            if (blockOpt.isPresent()) {
                return Optional.of(new ResolvedCost(blockOpt.get() / 9.0, "Emerald Block / 9"));
            }
        }
        return Optional.empty();
    }

    /** Exact Minecraft 1.20.2+ single zombie-villager cure discount (+125 reputation). */
    public static int applySingleCure(int baseCount, double priceMultiplier, boolean cured) {
        if (!cured) {
            return baseCount;
        }
        int discount = (int) Math.floor(125.0 * priceMultiplier);
        return Math.max(1, baseCount - discount);
    }

    public static List<MetaRow> compute(ModConfig config, ItemPriceCache cache, boolean cured, boolean booksOnly) {
        List<MetaRow> rows = new ArrayList<>();

        for (TradeDef t : TRADES) {
            if (booksOnly && !t.isEnchantedBook) {
                continue;
            }
            int effCount = applySingleCure(t.baseInputCount, t.priceMultiplier, cured);
            Optional<ResolvedCost> inPriceOpt = resolveIngredientCost(cache, t.inputKey);
            Optional<OrderListing> outOrderOpt = cache.getBestValidOrderByKey(t.outputKey, config.minOrderVolume);
            if (outOrderOpt.isEmpty()) {
                outOrderOpt = cache.getHighestAnyVolumeByKey(t.outputKey);
            }
            double extraCost = 0.0;
            boolean hasExtra = true;
            Optional<ResolvedCost> extraOpt = Optional.empty();
            if (t.extraKey != null && t.extraCount > 0) {
                extraOpt = resolveIngredientCost(cache, t.extraKey);
                if (extraOpt.isPresent()) {
                    extraCost = extraOpt.get().unitCost() * t.extraCount;
                } else {
                    hasExtra = false;
                }
            }

            boolean hasAll = inPriceOpt.isPresent() && outOrderOpt.isPresent() && hasExtra;
            double cost = hasAll ? (inPriceOpt.get().unitCost() * effCount) + extraCost : 0.0;
            double payout = outOrderOpt.isPresent() ? outOrderOpt.get().pricePerItem() * t.outputCount : 0.0;
            double profit = hasAll ? payout - cost : 0.0;

            String inputShort = EMERALD_KEY.equals(t.inputKey) ? "Em" : t.inputIcon.getName().getString();
            String costShort = t.extraCount > 0
                    ? effCount + " " + inputShort + " + " + t.extraCount + " Book"
                    : effCount + "x " + t.inputIcon.getName().getString()
                            + (cured && effCount < t.baseInputCount ? " (was " + t.baseInputCount + ")" : "");

            String costDesc = effCount + "x " + t.inputIcon.getName().getString()
                    + (cured && effCount < t.baseInputCount ? " (was " + t.baseInputCount + ")" : "")
                    + (t.extraCount > 0 ? " + " + t.extraCount + "x Book" : "");

            List<String> details = new ArrayList<>();
            details.add("Profession: " + t.profession);
            details.add("Cost: " + costDesc);
            if (inPriceOpt.isPresent() && !"direct /orders".equals(inPriceOpt.get().source())) {
                details.add("Input Cost Source: " + NumberFormatUtil.formatMoney(inPriceOpt.get().unitCost()) + " (" + inPriceOpt.get().source() + ")");
            }
            if (extraOpt.isPresent()) {
                details.add("Book Cost: " + NumberFormatUtil.formatMoney(extraOpt.get().unitCost()) + " (" + extraOpt.get().source() + ")");
            }
            details.add("Cure Status: " + (cured ? "Cured ONCE (1.20.2+ cap)" : "Uncured (base price)"));
            details.add("Price Multiplier: " + t.priceMultiplier + " (-" + (int) Math.floor(125.0 * t.priceMultiplier) + " off when cured)");
            if (t.note != null && !t.note.isBlank()) {
                details.add("Note: " + t.note);
            }
            if (!hasAll) {
                List<String> missing = new ArrayList<>();
                if (inPriceOpt.isEmpty()) missing.add(t.inputKey);
                if (!hasExtra && t.extraKey != null) missing.add(t.extraKey);
                if (outOrderOpt.isEmpty()) missing.add(t.outputKey);
                details.add("Missing live /orders price: " + String.join(", ", missing));
            } else {
                details.add("Order Volume: " + NumberFormatUtil.formatInt(outOrderOpt.get().remainingAmount()) + " req");
            }

            rows.add(new MetaRow(
                    t.displayName,
                    t.profession + (t.isEnchantedBook ? " · Book" : ""),
                    costShort,
                    new ItemStack(t.outputIcon, Math.max(1, t.outputCount)),
                    new ItemStack(t.inputIcon),
                    cost,
                    payout,
                    profit,
                    t.isEnchantedBook,
                    hasAll,
                    details,
                    outOrderOpt.map(o -> o.remainingAmount() / Math.max(1, t.outputCount)).orElse(0)
            ));
        }

        rows.sort(Comparator
                .comparing(MetaRow::hasAllPrices).reversed()
                .thenComparing(Comparator.comparingDouble(MetaRow::profit).reversed()));
        return rows;
    }
}
