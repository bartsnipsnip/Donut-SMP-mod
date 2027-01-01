package com.donutprofit.scanner;

import com.donutprofit.config.ModConfig;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.OrderListing;
import com.donutprofit.parser.OrderTooltipParser;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.Formatting;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Strictly passive reader for DonutSMP /orders container screens.
 *
 * - Never sends click packets or inventory actions
 * - Never runs /orders or any chat command in the background
 * - Never navigates pages automatically
 * - Only inspects the slots of the chest GUI the player already opened
 */
public final class PassiveOrderScanner {
    private static final int SCAN_INTERVAL_TICKS = 10;

    private static int tickCounter = 0;
    private static int lastSnapshotHash = 0;

    private PassiveOrderScanner() {}

    public static void register(ModConfig config, ItemPriceCache cache) {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof HandledScreen<?> handledScreen)) {
                return;
            }
            if (!isOrdersScreen(screen, config)) {
                return;
            }

            // Reset snapshot tracking each time the player manually opens a new /orders screen
            tickCounter = 0;
            lastSnapshotHash = 0;

            ScreenEvents.afterTick(screen).register(ticked -> {
                tickCounter++;
                if (tickCounter % SCAN_INTERVAL_TICKS != 0) {
                    return;
                }
                scanContainerReadOnly(handledScreen, cache);
            });
        });
    }

    private static boolean isOrdersScreen(Screen screen, ModConfig config) {
        String title = Formatting.strip(screen.getTitle().getString());
        if (title == null || title.isBlank()) {
            return false;
        }
        String lower = title.toLowerCase(Locale.ROOT);
        for (String keyword : config.ordersTitleKeywords) {
            if (lower.contains(keyword.toLowerCase(Locale.ROOT))) {
                return true;
            }
        }
        return false;
    }

    private static void scanContainerReadOnly(HandledScreen<?> handledScreen, ItemPriceCache cache) {
        ScreenHandler handler = handledScreen.getScreenHandler();
        int containerSlotCount = Math.max(0, handler.slots.size() - 36); // Exclude player inventory slots
        if (containerSlotCount == 0) {
            return;
        }

        // Compute lightweight hash so identical screens aren't re-parsed every half-second
        int hash = 17;
        for (int i = 0; i < containerSlotCount; i++) {
            Slot slot = handler.slots.get(i);
            ItemStack stack = slot.getStack();
            if (!stack.isEmpty()) {
                hash = 31 * hash + stack.getItem().hashCode();
                hash = 31 * hash + stack.getCount();
                hash = 31 * hash + stack.getComponents().hashCode();
            }
        }
        if (hash == lastSnapshotHash) {
            return;
        }
        lastSnapshotHash = hash;

        long now = System.currentTimeMillis();
        List<OrderListing> observed = new ArrayList<>();

        for (int i = 0; i < containerSlotCount; i++) {
            ItemStack stack = handler.slots.get(i).getStack();
            if (stack.isEmpty()) {
                continue;
            }
            OrderTooltipParser.parse(stack, now).ifPresent(observed::add);
        }

        if (!observed.isEmpty()) {
            cache.recordListings(observed);
        }
    }
}
