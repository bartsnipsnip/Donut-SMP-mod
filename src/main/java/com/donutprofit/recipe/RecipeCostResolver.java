package com.donutprofit.recipe;

import com.donutprofit.config.ModConfig;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.OrderListing;
import com.donutprofit.model.ProfitEntry;
import com.donutprofit.model.ProfitEntry.IngredientLine;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.recipebook.RecipeResultCollection;
import net.minecraft.client.recipebook.ClientRecipeBook;
import net.minecraft.item.ItemStack;
import net.minecraft.recipe.RecipeManager;
import net.minecraft.recipe.display.RecipeDisplay;
import net.minecraft.recipe.display.RecipeDisplayEntry;
import net.minecraft.recipe.display.ShapedCraftingRecipeDisplay;
import net.minecraft.recipe.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.recipe.display.SlotDisplay;
import net.minecraft.recipe.display.SlotDisplayContexts;
import net.minecraft.registry.Registries;
import net.minecraft.util.Identifier;
import net.minecraft.util.context.ContextParameterMap;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Resolves crafting ingredients using Minecraft 1.21.11's built-in client recipe APIs.
 *
 * Note on 1.21.2–1.21.11 networking:
 *   Vanilla no longer sends SynchronizeRecipesS2CPacket with raw RecipeEntry lists.
 *   Instead, ClientWorld exposes RecipeManager (property sets / station recipes) and
 *   ClientRecipeBook exposes unlocked crafting RecipeDisplayEntry objects with SlotDisplays.
 *   We verify RecipeManager availability first, then read crafting grids from ClientRecipeBook.
 */
public final class RecipeCostResolver {
    private RecipeCostResolver() {}

    public static List<ProfitEntry> calculateAll(ModConfig config, ItemPriceCache cache) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return List.of();
        }

        // Access built-in client RecipeManager from ClientWorld (1.21.11 API)
        RecipeManager recipeManager = client.world.getRecipeManager();
        if (recipeManager == null) {
            return List.of();
        }

        ClientRecipeBook recipeBook = client.player.getRecipeBook();
        ContextParameterMap context = SlotDisplayContexts.createParameters(client.world);

        // Keep the cheapest valid recipe per output item ID
        Map<Identifier, ProfitEntry> bestByOutput = new LinkedHashMap<>();

        for (RecipeResultCollection collection : recipeBook.getOrderedResults()) {
            for (RecipeDisplayEntry entry : collection.getAllRecipes()) {
                RecipeDisplay display = entry.display();
                List<SlotDisplay> ingredientSlots = extractCraftingSlots(display);
                if (ingredientSlots.isEmpty()) {
                    continue;
                }

                List<ItemStack> outputs = display.result().getStacks(context);
                if (outputs.isEmpty()) {
                    continue;
                }
                ItemStack outputStack = outputs.getFirst().copy();
                Identifier outputId = Registries.ITEM.getId(outputStack.getItem());
                int outputCount = Math.max(1, outputStack.getCount());

                // Enforce minimum 1,000+ order volume strictly, falling back to next highest valid order
                Optional<OrderListing> validOrderOpt =
                        cache.getBestValidOrder(outputId, config.minOrderVolume);
                if (validOrderOpt.isEmpty()) {
                    continue;
                }
                OrderListing validOrder = validOrderOpt.get();

                // Resolve ingredient costs from cached item prices
                Optional<List<IngredientLine>> resolvedOpt =
                        resolveIngredients(ingredientSlots, context, cache);
                if (resolvedOpt.isEmpty()) {
                    continue;
                }

                List<IngredientLine> allIngredients = resolvedOpt.get();
                double totalCraftCost = allIngredients.stream()
                        .mapToDouble(IngredientLine::subtotal)
                        .sum();

                // Select up to 2 main crafting ingredients (highest cost contribution, then count)
                List<IngredientLine> mainTwo = allIngredients.stream()
                        .sorted(Comparator.comparingDouble(IngredientLine::subtotal).reversed()
                                .thenComparing(Comparator.comparingInt(IngredientLine::count).reversed()))
                        .limit(2)
                        .toList();

                double validPayout = validOrder.pricePerItem() * outputCount;
                int skippedCount = cache.countSkippedAbove(
                        outputId, config.minOrderVolume, validOrder.pricePerItem()
                );
                OrderListing skippedHighest = skippedCount > 0
                        ? cache.getHighestAnyVolume(outputId).orElse(null)
                        : null;

                ProfitEntry candidate = new ProfitEntry(
                        outputId,
                        outputStack,
                        outputCount,
                        mainTwo,
                        allIngredients,
                        totalCraftCost,
                        validOrder.pricePerItem(),
                        validPayout,
                        validOrder.remainingAmount(),
                        skippedCount,
                        skippedHighest
                );

                ProfitEntry existing = bestByOutput.get(outputId);
                if (existing == null || candidate.netProfit() > existing.netProfit()) {
                    bestByOutput.put(outputId, candidate);
                }
            }
        }

        List<ProfitEntry> result = new ArrayList<>(bestByOutput.values());
        result.sort(Comparator.comparing(e -> e.outputStack().getName().getString()));
        return result;
    }

    private static List<SlotDisplay> extractCraftingSlots(RecipeDisplay display) {
        if (display instanceof ShapedCraftingRecipeDisplay shaped) {
            return shaped.ingredients();
        }
        if (display instanceof ShapelessCraftingRecipeDisplay shapeless) {
            return shapeless.ingredients();
        }
        return List.of();
    }

    private static Optional<List<IngredientLine>> resolveIngredients(
            List<SlotDisplay> slots,
            ContextParameterMap context,
            ItemPriceCache cache
    ) {
        Map<Identifier, MutableIngredient> aggregated = new LinkedHashMap<>();

        for (SlotDisplay slot : slots) {
            List<ItemStack> options = slot.getStacks(context);
            if (options.isEmpty()) {
                continue; // Empty slot inside a shaped crafting grid
            }

            // Pick the cheapest cached valid option for tag/multi-item ingredient slots
            ItemStack bestOption = null;
            double bestCost = Double.MAX_VALUE;

            for (ItemStack option : options) {
                if (option.isEmpty()) {
                    continue;
                }
                Identifier id = Registries.ITEM.getId(option.getItem());
                Optional<Double> costOpt = cache.getIngredientUnitCost(id);
                if (costOpt.isPresent() && costOpt.get() < bestCost) {
                    bestCost = costOpt.get();
                    bestOption = option;
                }
            }

            if (bestOption == null) {
                // Missing cached price for a required ingredient
                return Optional.empty();
            }

            Identifier chosenId = Registries.ITEM.getId(bestOption.getItem());
            MutableIngredient acc = aggregated.computeIfAbsent(
                    chosenId, id -> new MutableIngredient(id, bestOption.copyWithCount(1), bestCost)
            );
            acc.count += Math.max(1, bestOption.getCount());
        }

        if (aggregated.isEmpty()) {
            return Optional.empty();
        }

        List<IngredientLine> lines = aggregated.values().stream()
                .map(m -> new IngredientLine(m.id, m.stack, m.count, m.unitCost))
                .toList();
        return Optional.of(lines);
    }

    private static final class MutableIngredient {
        final Identifier id;
        final ItemStack stack;
        final double unitCost;
        int count = 0;

        MutableIngredient(Identifier id, ItemStack stack, double unitCost) {
            this.id = id;
            this.stack = stack;
            this.unitCost = unitCost;
        }
    }
}
