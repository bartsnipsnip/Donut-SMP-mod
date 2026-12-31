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

public final class RecipeCostResolver {
    private RecipeCostResolver() {}

    public static List<ProfitEntry> calculateAll(ModConfig config, ItemPriceCache cache) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || client.player == null) {
            return List.of();
        }

        RecipeManager recipeManager = client.world.getRecipeManager();
        if (recipeManager == null) {
            return List.of();
        }

        ClientRecipeBook recipeBook = client.player.getRecipeBook();
        ContextParameterMap context = SlotDisplayContexts.createParameters(client.world);

        Map<Identifier, ProfitEntry> bestByOutput = new LinkedHashMap<>();

        for (RecipeResultCollection collection : recipeBook.getOrderedResults()) {
            for (var entry : collection.getAllRecipes()) {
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

                Optional<OrderListing> validOrderOpt =
                        cache.getBestValidOrder(outputId, config.minOrderVolume);
                if (validOrderOpt.isEmpty()) {
                    continue;
                }
                OrderListing validOrder = validOrderOpt.get();

                Optional<List<IngredientLine>> resolvedOpt =
                        resolveIngredients(ingredientSlots, context, cache);
                if (resolvedOpt.isEmpty()) {
                    continue;
                }

                List<IngredientLine> allIngredients = resolvedOpt.get();
                double totalCraftCost = allIngredients.stream()
                        .mapToDouble(IngredientLine::subtotal)
                        .sum();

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
                continue;
            }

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
