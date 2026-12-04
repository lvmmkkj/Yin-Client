package com.yinclient.ui.clickgui;

import com.yinclient.module.Module;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.ui.Appearance;
import com.yinclient.ui.Motion;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.View;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Módulos em lista, com descrição completa, ou em grade de cartões. */
final class ModuleListView implements View {

    private static final int MIN_CARD_WIDTH = 86;
    private static final int MAX_COLUMNS = 4;
    private static final int PAD = 5;
    private static final int ICON = 16;

    private final Supplier<List<Module>> modules;
    private final Supplier<String> emptyMessage;
    private final Consumer<Module> openSettings;
    private final Consumer<String> describe;
    private final Appearance appearance;

    ModuleListView(Supplier<List<Module>> modules, Supplier<String> emptyMessage, Consumer<Module> openSettings,
                   Consumer<String> describe, Appearance appearance) {
        this.modules = modules;
        this.emptyMessage = emptyMessage;
        this.openSettings = openSettings;
        this.describe = describe;
        this.appearance = appearance;
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        List<Module> list = modules.get();
        if (list.isEmpty()) {
            return canvas.text(emptyMessage.get(), x, y + Theme.PADDING, width, Theme.TEXT_MUTED) + Theme.PADDING;
        }
        return appearance.listLayout() ? rows(canvas, list, x, y, width) : grid(canvas, list, x, y, width);
    }

    private int rows(Canvas canvas, List<Module> list, int x, int y, int width) {
        int offset = 0;
        for (Module module : list) {
            offset += row(canvas, module, x, y + offset, width) + Theme.GAP;
        }
        return offset - Theme.GAP;
    }

    private int row(Canvas canvas, Module module, int x, int y, int width) {
        boolean configurable = !module.getSettings().isEmpty();
        int secondWidth = configurable ? canvas.buttonWidth(">")
                : Math.max(canvas.buttonWidth("Tecla"), canvas.buttonWidth(canvas.keyName(module.getKeybind())));
        int controls = secondWidth + Theme.SWITCH_WIDTH + Theme.GAP;
        int textX = x + Theme.PADDING + (appearance.showIcons() ? ICON + Theme.PADDING : 2);
        int textWidth = x + width - Theme.PADDING - controls - Theme.PADDING - textX;
        int nameHeight = canvas.wrap(module.getName(), textWidth).size() * Canvas.LINE;
        int textHeight = nameHeight + canvas.wrap(module.getDescription(), textWidth).size() * Canvas.LINE + 1;
        int height = Math.max(textHeight, ICON) + 2 * PAD;

        background(canvas, module, x, y, width, height);
        int bar = Math.round((height - 2 * PAD) * Motion.progress(module, module.isEnabled()));
        if (bar > 0) {
            RenderUtils.roundedRect(x + 1, y + (height - bar) / 2, 2, bar, 1, Theme.ACCENT);
        }
        if (appearance.showIcons()) {
            ModuleIcons.draw(module, x + Theme.PADDING, y + (height - ICON) / 2);
        }
        int textY = y + (height - textHeight) / 2 + 1;
        canvas.text(module.getName(), textX, textY, textWidth, Theme.TEXT);
        canvas.text(module.getDescription(), textX, textY + nameHeight + 1, textWidth, Theme.TEXT_MUTED);

        int controlY = y + (height - Theme.CONTROL_HEIGHT) / 2;
        int right = x + width - Theme.PADDING;
        canvas.toggle(right - Theme.SWITCH_WIDTH, controlY, module, module.isEnabled(), (mx, b) -> module.toggle());
        secondControl(canvas, module, right - Theme.SWITCH_WIDTH - Theme.GAP - secondWidth, controlY, secondWidth);
        return height;
    }

    private int grid(Canvas canvas, List<Module> list, int x, int y, int width) {
        int columns = Math.max(1, Math.min(MAX_COLUMNS, (width + Theme.GAP) / (MIN_CARD_WIDTH + Theme.GAP)));
        int cardWidth = (width - (columns - 1) * Theme.GAP) / columns;
        int iconHeight = appearance.showIcons() ? ICON + PAD : 0;
        int offset = 0;
        for (int first = 0; first < list.size(); first += columns) {
            int last = Math.min(first + columns, list.size());
            // Cartões da mesma linha têm a altura do maior, sem cortar nomes.
            int nameHeight = 0;
            for (int i = first; i < last; i++) {
                nameHeight = Math.max(nameHeight,
                        canvas.wrap(list.get(i).getName(), cardWidth - 2 * PAD).size() * Canvas.LINE);
            }
            int height = PAD + iconHeight + nameHeight + Theme.GAP + 2 * Theme.CONTROL_HEIGHT + Theme.GAP + PAD;
            for (int i = first; i < last; i++) {
                card(canvas, list.get(i), x + (i - first) * (cardWidth + Theme.GAP), y + offset, cardWidth, height,
                        iconHeight, nameHeight);
            }
            offset += height + Theme.GAP;
        }
        return offset - Theme.GAP;
    }

    private void card(Canvas canvas, Module module, int x, int y, int width, int height, int iconHeight,
                      int nameHeight) {
        background(canvas, module, x, y, width, height);
        float lit = Motion.progress(module, module.isEnabled());
        if (lit > 0.01F) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS, Motion.fade(Theme.ACCENT, lit));
        }
        if (iconHeight > 0) {
            ModuleIcons.draw(module, x + (width - ICON) / 2, y + PAD);
        }
        int textY = y + PAD + iconHeight;
        for (String line : canvas.wrap(module.getName(), width - 2 * PAD)) {
            canvas.font.drawString(line, x + (width - canvas.font.getStringWidth(line)) / 2, textY, Theme.TEXT);
            textY += Canvas.LINE;
        }

        int controlY = y + PAD + iconHeight + nameHeight + Theme.GAP;
        secondControl(canvas, module, x + PAD, controlY, width - 2 * PAD);
        canvas.button(x + PAD, controlY + Theme.CONTROL_HEIGHT + Theme.GAP, width - 2 * PAD,
                module.isEnabled() ? "Ativado" : "Desativado", module.isEnabled(),
                module.isEnabled() ? Theme.TEXT : Theme.TEXT_MUTED, (mx, b) -> module.toggle());
    }

    /** Fundo clicável: alterna o módulo, ou abre as configurações com o botão direito. */
    private void background(Canvas canvas, Module module, int x, int y, int width, int height) {
        boolean hovered = canvas.hovered(x, y, width, height);
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, hovered ? Theme.SURFACE_HOVER : Theme.SURFACE);
        // Um clarão breve confirma a troca.
        float pulse = Motion.pulse(module);
        if (pulse > 0) {
            RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, Motion.fade(Theme.ACCENT_SOFT, pulse));
        }
        if (hovered && !appearance.listLayout()) {
            describe.accept(module.getDescription());
        }
        // Os controles, registrados depois, têm prioridade sobre o fundo.
        canvas.area(x, y, width, height, (mx, b) -> {
            if (b == 0) {
                module.toggle();
            } else if (b == 1 && !module.getSettings().isEmpty()) {
                openSettings.accept(module);
            }
        });
    }

    /** Abre as opções (onde está o atalho) ou, sem opções, define o atalho ali mesmo. */
    private void secondControl(Canvas canvas, Module module, int x, int y, int width) {
        if (module.getSettings().isEmpty()) {
            canvas.keybindButton(x, y, width, module.getKeybind());
        } else {
            String label = width > canvas.buttonWidth("Opções") ? "Opções" : ">";
            canvas.button(x, y, width, label, false, (mx, b) -> openSettings.accept(module));
        }
    }
}
