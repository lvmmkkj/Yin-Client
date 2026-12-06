package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.module.Category;
import com.yinclient.render.Theme;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

/** Menu de mods: categorias à esquerda, módulos ou opções à direita. */
public final class MenuView implements View {

    private static final int SIDEBAR = 90;
    private static final int HEADER = 24;
    private static final int FOOTER = 24;
    private static final int ROW = 22;
    private static final int[] COLORS = {0xFFFFFFFF, 0xFF7C6CFF, 0xFF6C8CFF, 0xFF5FD38D, 0xFFF2C94C, 0xFFE5636B};

    private final YinCore core;
    private final List<Hit> hits = new ArrayList<>();
    private Category category = Category.PVP;
    private YinModule selected;
    private int offset;
    private int rows;
    private int visibleRows = 1;

    public MenuView(YinCore core) {
        this.core = core;
    }

    private static final class Hit {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final IntConsumer action;

        private Hit(int x, int y, int width, int height, IntConsumer action) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.action = action;
        }

        private boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int panelWidth = Math.min(360, width - 16);
        int panelHeight = Math.min(224, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        canvas.fill(left, top, panelWidth, panelHeight, Theme.PANEL);
        canvas.fill(left, top, SIDEBAR, panelHeight, Theme.SIDEBAR);
        canvas.text("YIN CLIENT", left + 10, top + 9, Theme.ACCENT, true);

        int y = top + HEADER + 4;
        for (Category each : Category.values()) {
            if (modulesOf(each).isEmpty()) {
                continue;
            }
            button(canvas, left + 6, y, SIDEBAR - 12, 16, shortName(each), each == category, mouseX, mouseY, b -> {
                category = each;
                selected = null;
                offset = 0;
            });
            y += 20;
        }
        button(canvas, left + 6, top + panelHeight - 22, SIDEBAR - 12, 16, "Editar HUD", false, mouseX, mouseY,
                b -> core.platform().open(new HudEditorView(core)));

        int x = left + SIDEBAR + 8;
        int inner = panelWidth - SIDEBAR - 16;
        String title = selected == null ? category.getDisplayName() : selected.name();
        canvas.text(fit(canvas, title, inner), x, top + 9, Theme.TEXT, true);
        int listTop = top + HEADER;
        visibleRows = Math.max(1, (panelHeight - HEADER - FOOTER) / ROW);
        if (selected == null) {
            drawModules(canvas, x, listTop, inner, mouseX, mouseY);
        } else {
            YinModule module = selected;
            drawSettings(canvas, x, listTop, inner, mouseX, mouseY);
            int bottom = top + panelHeight - 22;
            button(canvas, x, bottom, 60, 16, "Voltar", false, mouseX, mouseY, b -> {
                selected = null;
                offset = 0;
            });
            button(canvas, x + 64, bottom, 70, 16, "Restaurar", false, mouseX, mouseY, b -> module.resetSettings());
        }
        drawScrollBar(canvas, left + panelWidth - 5, listTop, visibleRows * ROW - 2);
    }

    /** Mostra que a lista continua; a roda do mouse rola. */
    private void drawScrollBar(Canvas canvas, int x, int y, int height) {
        if (rows <= visibleRows) {
            return;
        }
        int size = Math.max(8, height * visibleRows / rows);
        canvas.fill(x, y, 2, height, Theme.CONTROL);
        canvas.fill(x, y + (height - size) * offset / (rows - visibleRows), 2, size, Theme.ACCENT);
    }

    private List<YinModule> modulesOf(Category wanted) {
        List<YinModule> found = new ArrayList<>();
        for (YinModule module : core.modules()) {
            if (module.category() == wanted) {
                found.add(module);
            }
        }
        return found;
    }

    private static String shortName(Category category) {
        switch (category) {
            case PERFORMANCE:
                return "Desempenho";
            case PVP:
                return "PvP";
            case VISUAL:
                return "Visuais";
            default:
                return "Utilidades";
        }
    }

    private void drawModules(Canvas canvas, int x, int top, int width, int mouseX, int mouseY) {
        List<YinModule> modules = modulesOf(category);
        rows = modules.size();
        clampOffset();
        for (int i = offset; i < rows && i < offset + visibleRows; i++) {
            YinModule module = modules.get(i);
            int y = top + (i - offset) * ROW;
            row(canvas, x, y, width, mouseX, mouseY);
            canvas.text(fit(canvas, module.name(), width - 84), x + 6, y + 6, Theme.TEXT, false);
            canvas.text("Opções", x + width - 74, y + 6, Theme.TEXT_MUTED, false);
            hits.add(new Hit(x, y, width - 36, ROW - 2, b -> {
                selected = module;
                offset = 0;
            }));
            toggle(canvas, x + width - 30, y + 4, module.isEnabled());
            hits.add(new Hit(x + width - 36, y, 36, ROW - 2, b -> module.setEnabled(!module.isEnabled())));
        }
    }

    private void drawSettings(Canvas canvas, int x, int top, int width, int mouseX, int mouseY) {
        List<Setting<?>> settings = new ArrayList<>();
        for (Setting<?> setting : selected.settings()) {
            if (selected.listed(setting)) {
                settings.add(setting);
            }
        }
        rows = settings.size();
        clampOffset();
        for (int i = offset; i < rows && i < offset + visibleRows; i++) {
            Setting<?> setting = settings.get(i);
            int y = top + (i - offset) * ROW;
            row(canvas, x, y, width, mouseX, mouseY);
            canvas.text(fit(canvas, setting.getName(), width - 112), x + 6, y + 6, Theme.TEXT, false);
            int right = x + width - 6;
            if (setting instanceof BooleanSetting) {
                BooleanSetting flag = (BooleanSetting) setting;
                toggle(canvas, right - 24, y + 4, flag.get());
                hits.add(new Hit(x, y, width, ROW - 2, b -> flag.toggle()));
            } else if (setting instanceof ModeSetting) {
                ModeSetting mode = (ModeSetting) setting;
                String value = fit(canvas, mode.get(), 96);
                canvas.text(value, right - canvas.textWidth(value), y + 6, Theme.ACCENT, false);
                hits.add(new Hit(x, y, width, ROW - 2, b -> mode.cycle()));
            } else if (setting instanceof NumberSetting) {
                NumberSetting number = (NumberSetting) setting;
                button(canvas, right - 76, y + 2, 16, 16, "-", false, mouseX, mouseY,
                        b -> number.set(number.get() - number.getStep()));
                button(canvas, right - 16, y + 2, 16, 16, "+", false, mouseX, mouseY,
                        b -> number.set(number.get() + number.getStep()));
                String value = format(number.get());
                canvas.text(value, right - 38 - canvas.textWidth(value) / 2, y + 6, Theme.TEXT, false);
            } else if (setting instanceof ColorSetting) {
                ColorSetting color = (ColorSetting) setting;
                canvas.fill(right - 24, y + 4, 24, 12, 0xFF000000 | color.current());
                if (color.isRainbow()) {
                    canvas.text("RGB", right - 48, y + 6, Theme.TEXT_MUTED, false);
                }
                hits.add(new Hit(x, y, width, ROW - 2, b -> nextColor(color, b)));
            }
        }
    }

    /** Botão esquerdo troca a cor, mantendo a opacidade; o direito liga o modo RGB. */
    private static void nextColor(ColorSetting color, int button) {
        if (button == 1) {
            color.setRainbow(!color.isRainbow());
            return;
        }
        int next = 0;
        for (int i = 0; i < COLORS.length; i++) {
            if ((COLORS[i] & 0x00FFFFFF) == (color.get() & 0x00FFFFFF)) {
                next = (i + 1) % COLORS.length;
            }
        }
        color.set(color.get() & 0xFF000000 | COLORS[next] & 0x00FFFFFF);
    }

    private static String format(double value) {
        return value == Math.rint(value) ? Long.toString((long) value)
                : Double.toString(Math.round(value * 100) / 100.0);
    }

    private static void row(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        boolean hover = mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + ROW - 2;
        canvas.fill(x, y, width, ROW - 2, hover ? Theme.SURFACE_HOVER : Theme.SURFACE);
    }

    private static void toggle(Canvas canvas, int x, int y, boolean on) {
        canvas.fill(x, y, 24, 12, on ? Theme.ACCENT : Theme.CONTROL_HOVER);
        canvas.fill(on ? x + 14 : x + 2, y + 2, 8, 8, 0xFFFFFFFF);
    }

    private void button(Canvas canvas, int x, int y, int width, int height, String label, boolean active, int mouseX,
                        int mouseY, IntConsumer action) {
        Hit hit = new Hit(x, y, width, height, action);
        int fill = active ? Theme.ACCENT : hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL;
        canvas.fill(x, y, width, height, fill);
        String shown = fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + (height - 8) / 2,
                active ? Theme.ON_ACCENT : Theme.TEXT, false);
        hits.add(hit);
    }

    /** Encurta com reticências, para o texto nunca invadir o vizinho. */
    static String fit(Canvas canvas, String text, int width) {
        if (canvas.textWidth(text) <= width) {
            return text;
        }
        String cut = text;
        while (!cut.isEmpty() && canvas.textWidth(cut + "...") > width) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut + "...";
    }

    private void clampOffset() {
        offset = Math.max(0, Math.min(offset, rows - visibleRows));
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        for (Hit hit : hits) {
            if (hit.contains(mouseX, mouseY)) {
                hit.action.accept(button);
                return;
            }
        }
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset -= direction;
        clampOffset();
    }

    @Override
    public void closed() {
        core.flush();
    }
}
