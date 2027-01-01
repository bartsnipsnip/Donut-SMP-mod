package com.donutprofit.meta;

import net.minecraft.item.ItemStack;
import java.util.List;

public record MetaRow(
        String title,
        String subtitle,
        String infoText,
        ItemStack outputStack,
        ItemStack inputStack,
        double cost,
        double payout,
        double profit,
        boolean highlightPurple,
        boolean hasAllPrices,
        List<String> detailLines,
        int maxRuns // how many times the buy order can be filled
) {}
