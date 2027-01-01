package com.donutprofit;

import com.donutprofit.api.DonutAuctionOrdersClient;
import com.donutprofit.config.ModConfig;
import com.donutprofit.gui.OrderProfitScreen;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.scanner.PassiveOrderScanner;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-only entrypoint for DonutProfit (Minecraft 1.21.11 + Fabric API).
 *
 * Compliance guarantee:
 *  - Zero mixins required
 *  - Zero automated click packets, macros, or background commands
 *  - Passively inspects item tooltips only after the player manually opens an /orders container
 */
public final class DonutProfitClient implements ClientModInitializer {
    public static final String MOD_ID = "donutprofit";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    public static final KeyBinding.Category KEY_CATEGORY =
            KeyBinding.Category.create(Identifier.of(MOD_ID, "main"));

    private static ModConfig config;
    private static ItemPriceCache priceCache;
    private static KeyBinding openGuiKey;

    @Override
    public void onInitializeClient() {
        config = ModConfig.load();
        priceCache = ItemPriceCache.load(config);

        openGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.donutprofit.open_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_O,
                KEY_CATEGORY
        ));

        // Register strictly read-only passive screen observer
        PassiveOrderScanner.register(config, priceCache);

        // Open/close our custom profit calculator screen on key press & auto-sync orders API
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.player != null && client.world != null) {
                DonutAuctionOrdersClient.maybeAutoSync(config, priceCache);
            }
            while (openGuiKey.wasPressed()) {
                if (client.player == null || client.world == null) {
                    continue;
                }
                if (client.currentScreen instanceof OrderProfitScreen) {
                    client.setScreen(null);
                } else {
                    client.setScreen(new OrderProfitScreen(client.currentScreen, config, priceCache));
                }
            }
        });

        // Flush cache and config cleanly on shutdown
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            config.save();
            priceCache.save();
        });

        LOGGER.info("DonutProfit initialized (minOrderVolume={}, passive-only).", config.minOrderVolume);
    }

    public static ModConfig getConfig() {
        return config;
    }

    public static ItemPriceCache getPriceCache() {
        return priceCache;
    }

    public static KeyBinding getOpenGuiKey() {
        return openGuiKey;
    }
}
