# DonutProfit (Minecraft 1.21.11 · Fabric)

Client-side Fabric mod that calculates crafting profit for **DonutSMP `/orders`** using Minecraft's built-in client `RecipeManager` and `ClientRecipeBook` display entries.

## Key Features
- **Custom Keybind GUI (`O`)**: Registered with the Minecraft 1.21.11 `KeyBinding.Category` API. Rebindable in *Controls → DonutProfit*.
- **Two GUI Tabs**:
  1. **Crafting Profit** — All craftable recipes with cached ingredient & payout prices.
  2. **Top Profit** — Sorted by highest **Net Profit** first (descending, ROI tie-breaker).
- **Row Layout**: Output item icon + up to 2 main crafting ingredients next to it + Total Craft Cost + Valid Order Payout Price + Net Profit.
- **1,000+ Item Order Filter with Automatic Fallback**: Any buy order requesting fewer than `1,000` items is filtered out automatically, falling back to the next highest valid order with `1,000+` items.
- **100% Passive & Zero Mixins**:
  - Hooks `ScreenEvents.AFTER_INIT` strictly read-only when you **manually** open an `/orders` container.
  - Zero automated click packets, zero macros, zero background `/orders` commands.

## Build Instructions
1. Install **JDK 21** and ensure `java -version` reports 21.x.
2. Extract this project folder and run:
   ```bash
   gradle build
   ```
   (or import into IntelliJ IDEA with the Minecraft Development plugin / Gradle wrapper).
3. Copy `build/libs/donutprofit-1.0.0.jar` into your `.minecraft/mods/` folder alongside **Fabric Loader 0.18.4+** and **Fabric API 0.141.1+1.21.11**.

## Configuration (`.minecraft/config/donutprofit.json`)
- `minOrderVolume`: Default `1000`. Orders below this remaining item count are ignored when picking payouts.
- `cacheTtlMinutes`: Default `120`. Automatically expires stale listings.
- `ordersTitleKeywords`: Case-insensitive container title substrings identifying DonutSMP `/orders` GUIs.
- `strictVolumeForIngredients`: Default `false`. When `false`, ingredient cost estimation can still use a raw cached listing if no 1,000+ listing was viewed yet.

## Note on Minecraft 1.21.11 Recipes
Starting in Minecraft 1.21.2+, Mojang removed `SynchronizeRecipesS2CPacket` and no longer syncs raw server recipe entries to clients. `RecipeCostResolver` checks `client.world.getRecipeManager()` and reads crafting grid displays from `client.player.getRecipeBook()` (`ShapedCraftingRecipeDisplay` / `ShapelessCraftingRecipeDisplay`), resolving ingredient options through `SlotDisplayContexts.createParameters(client.world)`.
