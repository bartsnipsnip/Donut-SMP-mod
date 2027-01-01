package com.donutprofit.meta;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.concurrent.atomic.AtomicBoolean;

public final class MetaIcons {
    private static final String SKIN_URL = "https://minotar.net/helm/bartsnipsnip/8.png";
    private static final AtomicBoolean HEAD_FETCH_STARTED = new AtomicBoolean(false);
    private static volatile int[] bartHeadPixels = null;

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

    /**
     * Draws BartSnipSnip's live Minecraft player head (8x8 helm overlay) inside a square box.
     * Fetches once on a daemon thread using standard Java ImageIO; falls back to a crisp
     * pixel-art head while loading or offline so zero texture API mismatches can occur.
     */
    public static void drawBartSnipSnipHead(DrawContext context, int x, int y, int size) {
        ensureHeadLoaded();
        int[] pixels = bartHeadPixels;
        if (pixels != null && pixels.length == 64) {
            int cell = Math.max(1, size / 8);
            int drawSize = cell * 8;
            int ox = x + (size - drawSize) / 2;
            int oy = y + (size - drawSize) / 2;
            context.fill(x, y, x + size, y + size, 0xFF140F0A);
            for (int py = 0; py < 8; py++) {
                for (int px = 0; px < 8; px++) {
                    int argb = pixels[py * 8 + px];
                    if (((argb >>> 24) & 0xFF) == 0) {
                        continue;
                    }
                    int x1 = ox + px * cell;
                    int y1 = oy + py * cell;
                    context.fill(x1, y1, x1 + cell, y1 + cell, argb);
                }
            }
            return;
        }
        drawFallbackBartHead(context, x, y, size);
    }

    private static void ensureHeadLoaded() {
        if (!HEAD_FETCH_STARTED.compareAndSet(false, true)) {
            return;
        }
        Thread worker = new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) URI.create(SKIN_URL).toURL().openConnection();
                conn.setConnectTimeout(5000);
                conn.setReadTimeout(5000);
                conn.setRequestProperty("User-Agent", "BartSnipSnip-Ultimate-Donut-SMP-Metas/1.0");
                if (conn.getResponseCode() == 200) {
                    try (InputStream in = conn.getInputStream()) {
                        BufferedImage img = ImageIO.read(in);
                        if (img != null && img.getWidth() >= 8 && img.getHeight() >= 8) {
                            int[] data = new int[64];
                            for (int py = 0; py < 8; py++) {
                                for (int px = 0; px < 8; px++) {
                                    data[py * 8 + px] = img.getRGB(px, py);
                                }
                            }
                            bartHeadPixels = data;
                        }
                    }
                }
            } catch (Throwable ignored) {
                // Keep crisp fallback pixel-art head when offline or blocked.
            } finally {
                if (conn != null) {
                    conn.disconnect();
                }
            }
        }, "DonutProfit-BartHead");
        worker.setDaemon(true);
        worker.start();
    }

    private static void drawFallbackBartHead(DrawContext context, int x, int y, int size) {
        int s = Math.max(1, size / 8);
        int ox = x + (size - s * 8) / 2;
        int oy = y + (size - s * 8) / 2;
        context.fill(x, y, x + size, y + size, 0xFF1E5E3E);
        context.fill(ox + s, oy + s, ox + s * 7, oy + s * 7, 0xFF2FA86E);
        context.fill(ox + s * 2, oy + s * 2, ox + s * 3, oy + s * 4, 0xFFFFFFFF);
        context.fill(ox + s * 5, oy + s * 2, ox + s * 6, oy + s * 4, 0xFFFFFFFF);
        context.fill(ox + s * 2, oy + s * 5, ox + s * 6, oy + s * 6, 0xFF143D29);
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
