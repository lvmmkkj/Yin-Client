package com.yinclient.ui.clickgui;

import com.yinclient.module.impl.visual.cosmetics.Cosmetics;
import com.yinclient.module.impl.visual.cosmetics.Outfit;
import com.yinclient.module.impl.visual.cosmetics.Slot;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.Setting;
import com.yinclient.ui.Motion;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.SettingsView;
import com.yinclient.ui.widget.View;

import java.util.List;

/** Catálogo de cosméticos: lugares, cores e a grade de itens. */
final class CosmeticsView implements View {

    private static final int MIN_CARD = 62;
    private static final int THUMB = 48;
    private static final int[] SWATCHES = {0xFFECEEF4, 0xFF23252E, 0xFF8B7BFF, 0xFF4F8BFF, 0xFF4CD3F0,
            0xFFF272B6, 0xFFE5484D, 0xFFF29A4B, 0xFFF5C84C, 0xFF9B6B4A};

    private final Cosmetics cosmetics;
    private final SettingsView rows;
    /** Uma chave estável por item, para animar a seleção. */
    private final Object[][] keys = new Object[Slot.values().length][];
    private Slot slot = Slot.CAPE;
    private Runnable resetScroll = () -> {
    };

    CosmeticsView(Cosmetics cosmetics, Runnable back) {
        this.cosmetics = cosmetics;
        this.rows = new SettingsView(cosmetics, back);
        for (Slot each : Slot.values()) {
            Object[] row = new Object[each.count()];
            for (int i = 0; i < row.length; i++) {
                row[i] = new Object();
            }
            keys[each.ordinal()] = row;
        }
    }

    void onCategoryChange(Runnable action) {
        this.resetScroll = action;
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        int offset = drawOutfits(canvas, x, y, width) + Theme.PADDING;
        offset += drawTabs(canvas, x, y + offset, width) + Theme.PADDING;
        if (cosmetics.selected(slot) != 0 || slot == Slot.CAPE) {
            offset += drawSwatches(canvas, x, y + offset, width) + Theme.PADDING;
        }

        int columns = Math.max(1, (width + Theme.GAP) / (MIN_CARD + Theme.GAP));
        int card = (width - (columns - 1) * Theme.GAP) / columns;
        for (int first = 0; first < slot.count(); first += columns) {
            int last = Math.min(slot.count(), first + columns);
            int lines = 1;
            for (int i = first; i < last; i++) {
                lines = Math.max(lines, canvas.wrap(slot.option(i), card - 4).size());
            }
            int height = THUMB + lines * Canvas.LINE + 6;
            for (int i = first; i < last; i++) {
                drawCard(canvas, i, x + (i - first) * (card + Theme.GAP), y + offset, card, height);
            }
            offset += height + Theme.GAP;
        }
        offset += Theme.PADDING - Theme.GAP;

        offset += rows.setting(canvas, cosmetics.color(slot), x, y + offset, width) + Theme.GAP;
        for (Setting<?> setting : cosmetics.extras(slot)) {
            offset += rows.setting(canvas, setting, x, y + offset, width) + Theme.GAP;
        }
        return offset - Theme.GAP;
    }

    /** Conjuntos prontos e sorteio, para vestir tudo de uma vez. */
    private int drawOutfits(Canvas canvas, int x, int y, int width) {
        canvas.font.drawString("Conjuntos prontos", x + 1, y, Theme.TEXT_MUTED);
        int top = y + Canvas.LINE + Theme.GAP;
        int column = 0;
        int line = 0;
        for (Outfit outfit : Outfit.values()) {
            int button = canvas.buttonWidth(outfit.title()) + 8;
            if (column > 0 && column + button > width) {
                column = 0;
                line += Theme.CONTROL_HEIGHT + Theme.GAP;
            }
            canvas.button(x + column, top + line, button, "", false, (mx, b) -> cosmetics.wear(outfit));
            // Todo conjunto tem aura, e a cor dela é a mais viva.
            RenderUtils.circle(x + column + 7, top + line + Theme.CONTROL_HEIGHT / 2.0F, 2.5F,
                    outfit.color(Slot.AURA));
            canvas.font.drawString(outfit.title(), x + column + 13, top + line + 3, Theme.TEXT);
            column += button + Theme.GAP;
        }
        int shuffle = canvas.buttonWidth("Sortear");
        if (column > 0 && column + shuffle > width) {
            column = 0;
            line += Theme.CONTROL_HEIGHT + Theme.GAP;
        }
        canvas.button(x + column, top + line, shuffle, "Sortear", false, Theme.ACCENT, (mx, b) -> cosmetics.shuffle());
        return top - y + line + Theme.CONTROL_HEIGHT;
    }

    private int drawTabs(Canvas canvas, int x, int y, int width) {
        int column = 0;
        int line = 0;
        for (Slot each : Slot.values()) {
            int button = canvas.buttonWidth(each.title());
            if (column > 0 && column + button > width) {
                column = 0;
                line += Theme.CONTROL_HEIGHT + Theme.GAP;
            }
            canvas.button(x + column, y + line, button, each.title(), slot == each, (mx, b) -> {
                slot = each;
                resetScroll.run();
            });
            // Um ponto marca os lugares em uso.
            if (cosmetics.selected(each) != 0 && slot != each) {
                RenderUtils.circle(x + column + button - 3, y + line + 3, 1.5F, Theme.ACCENT);
            }
            column += button + Theme.GAP;
        }
        return line + Theme.CONTROL_HEIGHT;
    }

    private int drawSwatches(Canvas canvas, int x, int y, int width) {
        ColorSetting color = cosmetics.color(slot);
        int step = Math.min(17, width / SWATCHES.length);
        float radius = Math.min(6, step / 2.0F - 1);
        for (int i = 0; i < SWATCHES.length; i++) {
            int value = SWATCHES[i];
            float centerX = x + i * step + step / 2.0F;
            if (!color.isRainbow() && (color.get() & 0x00FFFFFF) == (value & 0x00FFFFFF)) {
                RenderUtils.softRing(centerX, y + 7, radius + 1.5F, 0.8F, Theme.TEXT);
            }
            RenderUtils.circle(centerX, y + 7, radius, value);
            canvas.area(x + i * step, y, step, 14, (mx, b) -> {
                color.setRainbow(false);
                color.set(color.get() & 0xFF000000 | value & 0x00FFFFFF);
            });
        }
        return 14;
    }

    private void drawCard(Canvas canvas, int index, int x, int y, int width, int height) {
        boolean chosen = cosmetics.selected(slot) == index;
        Object key = keys[slot.ordinal()][index];
        float lit = Motion.progress(key, chosen);
        int base = canvas.hovered(x, y, width, height) ? Theme.SURFACE_HOVER : Theme.SURFACE;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 1,
                Motion.mix(base, Motion.mix(base, Theme.ACCENT, 0.22F), lit));
        if (lit > 0.01F) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS + 1, Motion.fade(Theme.ACCENT, lit));
        }
        if (index == 0) {
            float centerX = x + width / 2.0F;
            float centerY = y + 3 + THUMB / 2.0F;
            RenderUtils.softRing(centerX, centerY, 8, 1, Theme.TEXT_MUTED);
            RenderUtils.ribbon(new float[]{centerX - 5, centerX + 5, centerX + 6},
                    new float[]{centerY + 5, centerY - 5, centerY - 6}, 3, 1.2F, Theme.TEXT_MUTED);
        } else {
            cosmetics.drawThumbnail(slot, index, x + 3, y + 3, width - 6, THUMB - 2);
        }
        int textY = y + THUMB + 4;
        for (String line : canvas.wrap(slot.option(index), width - 4)) {
            canvas.font.drawString(line, x + (width - canvas.font.getStringWidth(line)) / 2, textY,
                    chosen ? Theme.TEXT : Theme.TEXT_MUTED);
            textY += Canvas.LINE;
        }
        canvas.area(x, y, width, height, (mx, b) -> cosmetics.select(slot, index));
    }
}
