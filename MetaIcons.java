package com.donutprofit.meta;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class MetaIcons {
    private MetaIcons() {}

    /** Renders the crisp header icon inside a 24x24 box at (x, y). */
    public static void drawTabIcon(DrawContext context, MetaTab tab, int x, int y) {
        switch (tab) {
            case CRAFTER -> context.drawItem(new ItemStack(Items.CRAFTER), x + 4, y + 4);
            case VILLAGERS -> drawVillagerHead(context, x + 2, y + 2, 20);
            case SMELTING -> context.drawItem(new ItemStack(Items.FURNACE), x + 4, y + 4);
            case BONEMEAL -> context.drawItem(new ItemStack(Items.BONE_MEAL), x + 4, y + 4);
        }
    }

    /** Draws a classic Minecraft Villager head using crisp fill rectangles (no external texture). */
    public static void drawVillagerHead(DrawContext context, int x, int y, int size) {
        int s = Math.max(1, size / 8);
        // Base skin & outline
        context.fill(x, y, x + size, y + size, 0xFF2E1B10);
        context.fill(x + s / 2, y + s / 2, x + size - s / 2, y + size - s / 2, 0xFFB57D5D);
        // Forehead shading
        context.fill(x + s / 2, y + s / 2, x + size - s / 2, y + s * 2, 0xFFA36B4D);
        // Unibrow
        context.fill(x + s, y + s * 3, x + size - s, y + s * 3 + Math.max(1, s), 0xFF3A2315);
        // Eyes (white + emerald green pupils)
        int eyeY = y + s * 4;
        context.fill(x + s, eyeY, x + s * 3, eyeY + s, 0xFFF4F4F4);
        context.fill(x + s * 2, eyeY, x + s * 3, eyeY + s, 0xFF209E48);
        context.fill(x + s * 5, eyeY, x + s * 7, eyeY + s, 0xFFF4F4F4);
        context.fill(x + s * 5, eyeY, x + s * 6, eyeY + s, 0xFF209E48);
        // Protruding villager nose
        context.fill(x + s * 3, eyeY, x + s * 5, y + s * 7, 0xFF855237);
        context.fill(x + s * 3 + 1, eyeY + 1, x + s * 5 - 1, y + s * 7 - 1, 0xFF9C6346);
        // Mouth
        context.fill(x + s * 2, y + s * 7, x + s * 6, y + size - s / 2, 0xFF5E3622);
    }
}
