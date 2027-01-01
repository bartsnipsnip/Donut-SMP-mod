package com.donutprofit.model;

import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;

import java.util.List;

/**
 * Computed crafting profit row rendered in OrderProfitScreen.
 */
public record ProfitEntry(
        Identifier outputId,
        ItemStack outputStack,
        int outputCount,
        List<IngredientLine> mainIngredients,
        List<IngredientLine> allIngredients,
        double totalCraftCost,
        double validOrderUnitPrice,
        double validOrderPayout,
        int validOrderVolume,
        int skippedSmallOrders,
        OrderListing skippedHighestOrder
) {
    public double netProfit() {
        return validOrderPayout - totalCraftCost;
    }

    public double roiPercent() {
        if (totalCraftCost <= 0.0) {
            return 0.0;
        }
        return (netProfit() / totalCraftCost) * 100.0;
    }

    public boolean usedFallback() {
        return skippedSmallOrders > 0;
    }

    public record IngredientLine(
            Identifier itemId,
            ItemStack stack,
            int count,
            double unitCost
    ) {
        public double subtotal() {
            return count * unitCost;
        }
    }
}
