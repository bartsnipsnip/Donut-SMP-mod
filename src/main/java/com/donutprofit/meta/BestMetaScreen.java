package com.donutprofit.gui;

import com.donutprofit.config.ModConfig;
import com.donutprofit.meta.BonemealData;
import com.donutprofit.meta.MetaRow;
import com.donutprofit.meta.SmeltingData;
import com.donutprofit.meta.VillagerTradeData;
import com.donutprofit.model.ItemPriceCache;
import com.donutprofit.model.ProfitEntry;
import com.donutprofit.recipe.RecipeCostResolver;
import com.donutprofit.util.NumberFormatUtil;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Curtains + drum roll, then three skill levels. */
public final class BestMetaScreen extends Screen {
    private static final int DRUM_TICKS = 60;  // 3 seconds closed
    private static final int OPEN_TICKS = 24;  // 1.2 seconds opening

    private enum Level {
        BEGINNER("Beginner", "1m - 50m", 50_000_000d),
        INTERMEDIATE("Intermediate", "50m - 400m", 400_000_000d),
        ADVANCED("Advanced", "1b+", 1_000_000_000d);

        final String label, range;
        final double budget;

        Level(String label, String range, double budget) {
            this.label = label;
            this.range = range;
            this.budget = budget;
        }
    }

    private record Pick(String name, String type, double profit, double spend) {}

    private final Screen parent;
    private final ModConfig config;
    private final ItemPriceCache cache;
    private final List<ButtonWidget> levelButtons = new ArrayList<>();
    private ButtonWidget backButton;
    private Level selected;
    private List<Pick> picks = List.of();
    private int ticks = 0;

    public BestMetaScreen(Screen parent, ModConfig config, ItemPriceCache cache) {
        super(Text.literal("Best Meta"));
        this.parent = parent;
        this.config = config;
        this.cache = cache;
    }

    @Override
    protected void init() {
        levelButtons.clear();
        int w = Math.min(130, (this.width - 40) / 3);
        int gap = 8;
        int x = (this.width - (w * 3 + gap * 2)) / 2;
        for (Level level : Level.values()) {
            ButtonWidget button = ButtonWidget.builder(Text.literal(level.label), b -> select(level))
                    .dimensions(x, this.height / 2 - 35, w, 70).build();
            levelButtons.add(this.addDrawableChild(button));
            x += w + gap;
        }
        backButton = this.addDrawableChild(ButtonWidget.builder(Text.literal("Back"), b -> {
            selected = null;
            updateButtons();
        }).dimensions(this.width / 2 - 40, this.height - 30, 80, 20).build());
        updateButtons();
    }

    private void updateButtons() {
        boolean open = ticks >= DRUM_TICKS + OPEN_TICKS;
        for (ButtonWidget button : levelButtons) button.visible = open && selected == null;
        backButton.visible = selected != null;
    }

    @Override
    public void tick() {
        if (ticks > DRUM_TICKS + OPEN_TICKS) return;
        ticks++;
        if (this.client != null && this.client.player != null) {
            // Drum roll that speeds up for the last second, then one big hit
            if (ticks < DRUM_TICKS && (ticks > 40 || ticks % 2 == 0)) {
                float volume = 0.25f + 0.5f * ticks / DRUM_TICKS;
                this.client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_SNARE.value(), volume, 1.0f);
            } else if (ticks == DRUM_TICKS) {
                this.client.player.playSound(SoundEvents.BLOCK_NOTE_BLOCK_BASEDRUM.value(), 1.0f, 0.8f);
            }
        }
        updateButtons();
    }

    private void select(Level level) {
        selected = level;
        picks = scan(level.budget);
        updateButtons();
    }

    /** Ranks everything in the mod by total profit possible with this budget. */
    private List<Pick> scan(double budget) {
        Map<String, Pick> best = new HashMap<>();
        for (ProfitEntry e : RecipeCostResolver.calculateAll(config, cache)) {
            add(best, e.outputStack().getName().getString(), "Craft", e.netProfit(),
                    e.totalCraftCost(), e.validOrderVolume() / Math.max(1, e.outputCount()), budget);
        }
        addRows(best, "Villager", VillagerTradeData.compute(config, cache, false, false), budget);
        addRows(best, "Smelt", SmeltingData.compute(config, cache), budget);
        for (BonemealData.Source source : BonemealData.Source.values()) {
            addRows(best, "Farm", BonemealData.compute(config, cache, source), budget);
        }
        return best.values().stream()
                .sorted(Comparator.comparingDouble(Pick::profit).reversed())
                .limit(8)
                .toList();
    }

    private void addRows(Map<String, Pick> best, String type, List<MetaRow> rows, double budget) {
        for (MetaRow r : rows) {
            if (r.hasAllPrices()) add(best, r.title(), type, r.profit(), r.cost(), r.maxRuns(), budget);
        }
    }

    private void add(Map<String, Pick> best, String name, String type, double profit,
                     double cost, int maxRuns, double budget) {
        if (profit <= 0 || cost <= 0) return;
        double runs = Math.min(Math.floor(budget / cost), maxRuns);
        if (runs < 1) return;
        Pick pick = new Pick(name, type, profit * runs, cost * runs);
        best.merge(type + name, pick, (a, b) -> a.profit() >= b.profit() ? a : b);
    }

    private static int rainbow(float offset) {
        float hue = ((System.currentTimeMillis() % 3000L) / 3000f + offset) % 1f;
        return 0xFF000000 | java.awt.Color.HSBtoRGB(hue, 0.85f, 1f);
    }

    /** Dark box with a 3px color-cycling rainbow outline, drawn over a button. */
    static void drawRainbowBox(DrawContext context, TextRenderer text, ButtonWidget button, float offset) {
        if (button == null || !button.visible) return;
        int x = button.getX(), y = button.getY(), w = button.getWidth(), h = button.getHeight();
        context.fill(x, y, x + w, y + h, button.isHovered() ? 0xFF3A2A48 : 0xFF17111D);
        for (int px = 0; px < w; px += 4) {
            int end = Math.min(x + w, x + px + 4);
            context.fill(x + px, y, end, y + 3, rainbow(offset + (float) px / (2 * (w + h))));
            context.fill(x + px, y + h - 3, end, y + h, rainbow(offset + (float) (2 * w + h - px) / (2 * (w + h))));
        }
        for (int py = 0; py < h; py += 4) {
            int end = Math.min(y + h, y + py + 4);
            context.fill(x + w - 3, y + py, x + w, end, rainbow(offset + (float) (w + py) / (2 * (w + h))));
            context.fill(x, y + py, x + 3, end, rainbow(offset + (float) (2 * w + 2 * h - py) / (2 * (w + h))));
        }
        context.drawCenteredTextWithShadow(text, button.getMessage(), x + w / 2, y + (h - 8) / 2, 0xFFFFFFFF);
    }

    private void drawCurtain(DrawContext context, int from, int to) {
        int[] folds = {0xFFA0101C, 0xFF84101A, 0xFF5C040C, 0xFF84101A};
        for (int px = from; px < to; px += 8) {
            context.fill(px, 0, Math.min(to, px + 8), this.height, folds[Math.floorMod((px - from) / 8, 4)]);
        }
        context.fill(from, this.height - 8, to, this.height - 5, 0xFFE0B040); // gold trim
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, this.width, this.height, 0xF00B080C);
        super.render(context, mouseX, mouseY, delta);
        int middle = this.width / 2;

        for (int i = 0; i < levelButtons.size(); i++) {
            drawRainbowBox(context, this.textRenderer, levelButtons.get(i), i / 3f);
        }

        if (selected != null) {
            context.drawCenteredTextWithShadow(this.textRenderer,
                    selected.label + " (" + selected.range + ")", middle, 14, rainbow(0f));
            int y = 36;
            if (picks.isEmpty()) {
                context.drawCenteredTextWithShadow(this.textRenderer,
                        "Nothing found. Press Sync Orders first.", middle, y, 0xFFFFFFFF);
            }
            for (Pick p : picks) {
                if (y > this.height - 55) break;
                context.drawCenteredTextWithShadow(this.textRenderer,
                        p.name() + " (" + p.type() + ")", middle, y, 0xFFFFE08A);
                context.drawCenteredTextWithShadow(this.textRenderer,
                        "+" + NumberFormatUtil.formatMoney(p.profit()) + " profit, spend "
                                + NumberFormatUtil.formatMoney(p.spend()), middle, y + 10, 0xFF4ADE80);
                y += 24;
            }
            drawRainbowBox(context, this.textRenderer, backButton, 0.5f);
        }

        float progress = Math.max(0f, Math.min(1f, (ticks + delta - DRUM_TICKS) / OPEN_TICKS));
        if (progress < 1f) {
            int half = (int) (middle * (1f - progress * progress * (3f - 2f * progress)));
            drawCurtain(context, 0, half);
            drawCurtain(context, this.width - half - (this.width % 2), this.width);
        }
    }

    @Override
    public void close() {
        if (this.client != null) this.client.setScreen(parent);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}

