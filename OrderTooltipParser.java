package com.donutprofit.parser;

import com.donutprofit.model.OrderListing;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads ItemStack lore from an already-opened /orders container screen.
 * Handles common DonutSMP formatting variants:
 *   - "Price: $1,250 each"
 *   - "Pay per item: $1.4K"
 *   - "Unit Price: $2.5M"
 *   - "Amount: 2,500"
 *   - "Remaining: 1,850"
 *   - "Quantity: 120 / 5,000"
 *   - "Needed: 10,000x"
 */
public final class OrderTooltipParser {
    private static final Pattern PRICE_EACH_PATTERN = Pattern.compile(
            "(?:price|pay|payout|paying|reward|each|per\\s+item|unit)[^$\\d]{0,18}\\$?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?\\s*[kmbKMB]?)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern CURRENCY_PATTERN = Pattern.compile(
            "\\$\\s*([0-9][0-9,]*(?:\\.[0-9]+)?\\s*[kmbKMB]?)"
    );

    private static final Pattern PROGRESS_AMOUNT_PATTERN = Pattern.compile(
            "(?:amount|qty|quantity|delivered|filled|progress)\\s*[:\\-]?\\s*([0-9][0-9,]*)\\s*/\\s*([0-9][0-9,]*)",
            Pattern.CASE_INSENSITIVE
    );

    private static final Pattern REMAINING_AMOUNT_PATTERN = Pattern.compile(
            "(?:remaining|needed|need|buying|requesting|wanted|amount|quantity|qty|left)\\s*[:\\-]?\\s*([0-9][0-9,]*(?:\\.[0-9]+)?\\s*[kmbKMB]?)\\s*x?",
            Pattern.CASE_INSENSITIVE
    );

    private OrderTooltipParser() {}

    public static Optional<OrderListing> parse(ItemStack stack, long nowMs) {
        if (stack.isEmpty()) {
            return Optional.empty();
        }
        LoreComponent lore = stack.get(DataComponentTypes.LORE);
        if (lore == null || lore.lines().isEmpty()) {
            return Optional.empty();
        }

        Double pricePerItem = null;
        Integer remainingAmount = null;
        Integer totalAmount = null;

        for (Text line : lore.lines()) {
            String raw = Formatting.strip(line.getString());
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String lower = raw.toLowerCase(Locale.ROOT);

            // 1. Parse unit payout price (prefer explicit "price/each/per item" lines)
            if (pricePerItem == null) {
                boolean isTotalLine = lower.contains("total") || lower.contains("escrow") || lower.contains("worth");
                if (!isTotalLine) {
                    Matcher pm = PRICE_EACH_PATTERN.matcher(raw);
                    if (pm.find()) {
                        pricePerItem = parseCompactNumber(pm.group(1));
                    } else if (lower.contains("each") || lower.contains("/item") || lower.contains("per ")) {
                        Matcher cm = CURRENCY_PATTERN.matcher(raw);
                        if (cm.find()) {
                            pricePerItem = parseCompactNumber(cm.group(1));
                        }
                    }
                }
            }

            // 2. Parse "delivered / total" progress fraction first (most accurate remaining count)
            if (remainingAmount == null) {
                Matcher progress = PROGRESS_AMOUNT_PATTERN.matcher(raw);
                if (progress.find()) {
                    double delivered = parseCompactNumber(progress.group(1));
                    double total = parseCompactNumber(progress.group(2));
                    if (total > 0 && total >= delivered) {
                        totalAmount = (int) Math.round(total);
                        remainingAmount = (int) Math.round(total - delivered);
                        continue;
                    }
                }
            }

            // 3. Parse explicit remaining / needed / amount line
            if (remainingAmount == null && !lower.contains("$") && !lower.contains("price")) {
                Matcher am = REMAINING_AMOUNT_PATTERN.matcher(raw);
                if (am.find()) {
                    double parsed = parseCompactNumber(am.group(1));
                    if (parsed > 0 && parsed < Integer.MAX_VALUE) {
                        int count = (int) Math.round(parsed);
                        remainingAmount = count;
                        totalAmount = count;
                    }
                }
            }
        }

        if (pricePerItem == null || pricePerItem <= 0 || remainingAmount == null || remainingAmount <= 0) {
            return Optional.empty();
        }

        Identifier itemId = Registries.ITEM.getId(stack.getItem());
        int finalTotal = totalAmount != null ? totalAmount : remainingAmount;

        return Optional.of(new OrderListing(
                itemId.toString(),
                pricePerItem,
                remainingAmount,
                finalTotal,
                nowMs,
                "Orders GUI"
        ));
    }

    /** Parses numbers like "1,250", "4.5K", "2.1m", "1b" into doubles. */
    public static double parseCompactNumber(String raw) {
        if (raw == null) {
            return -1;
        }
        String clean = raw.replace(",", "").trim().toUpperCase(Locale.ROOT);
        double multiplier = 1.0;

        if (clean.endsWith("K")) {
            multiplier = 1_000.0;
            clean = clean.substring(0, clean.length() - 1).trim();
        } else if (clean.endsWith("M")) {
            multiplier = 1_000_000.0;
            clean = clean.substring(0, clean.length() - 1).trim();
        } else if (clean.endsWith("B")) {
            multiplier = 1_000_000_000.0;
            clean = clean.substring(0, clean.length() - 1).trim();
        }

        try {
            return Double.parseDouble(clean) * multiplier;
        } catch (NumberFormatException ignored) {
            return -1;
        }
    }
}
