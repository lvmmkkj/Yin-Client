package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.module.Hud;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.render.Theme;
import com.yinclient.setting.Setting;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

/**
 * Editor do HUD no layout do client 1.8.9: os elementos com contorno, uma barra no meio da tela, a lista de
 * elementos num painel lateral e, sob o elemento escolhido, uma barra rápida com tamanho, chave e opções.
 */
public final class HudEditorView implements View {

    /** Grade de apoio, lembrada enquanto o jogo está aberto. */
    private static boolean grid = true;

    private static final int MARGIN = 4;
    private static final int PANEL_WIDTH = 176;
    private static final int PANEL_HEIGHT = 220;
    private static final int CONTROL = Theme.CONTROL_HEIGHT;
    private static final int BAR_NAME = 96;
    private static final int SCROLL_STEP = 24;
    private static final int REACH = 4;
    private static final int HANDLE = 4;

    private final YinCore core;
    /** Áreas clicáveis da barra e do painel, em unidades do menu. */
    private final List<Hit> hits = new ArrayList<>();
    private Canvas canvas;
    private int width;
    private int height;
    private float factor = 1;
    private Hud selected;
    /** Os escolhidos juntos (Ctrl + clique ou caixa arrastada no vazio), que se movem como um só. */
    private final java.util.Set<Hud> group = new java.util.LinkedHashSet<>();
    /** Canto onde a caixa de seleção começou, ou -1 sem caixa. */
    private int boxX = -1;
    private int boxY;
    private int boxToX;
    private int boxToY;
    private int lastX;
    private int lastY;
    private Hud dragged;
    /** Elemento cuja escala está sendo puxada pela alça do canto, como a caixa de escala do Lunar. */
    private Hud resized;
    private double resizeFrom;
    private int resizeWidth;
    private int grabX;
    private int grabY;
    private boolean listing;
    private int scroll;
    private int maxScroll;
    private static final int UNDO_LIMIT = 50;
    /** GLFW_KEY_Z. */
    private static final int KEY_Z = 90;
    /** Estados anteriores dos elementos, para o Ctrl+Z; {@code current} é o último registrado. */
    private final Deque<List<Object>> undo = new ArrayDeque<>();
    private List<Object> current;
    private int guideX = Snap.NONE;
    private int guideY = Snap.NONE;

    public HudEditorView(YinCore core) {
        this.core = core;
    }

    /** Ligado e valores de cada elemento, na ordem de {@link #elements()}. */
    private List<Object> snapshot() {
        List<Object> state = new ArrayList<>();
        for (Hud hud : elements()) {
            state.add(hud.isEnabled());
            for (Setting<?> setting : hud.settings()) {
                state.add(setting.toJson());
            }
        }
        return state;
    }

    private void record() {
        List<Object> now = snapshot();
        if (current != null && !now.equals(current)) {
            undo.push(current);
            if (undo.size() > UNDO_LIMIT) {
                undo.removeLast();
            }
        }
        current = now;
    }

    private void undo() {
        record();
        if (undo.isEmpty()) {
            return;
        }
        current = undo.pop();
        int i = 0;
        for (Hud hud : elements()) {
            hud.setEnabled((Boolean) current.get(i++));
            for (Setting<?> setting : hud.settings()) {
                setting.fromJson((com.google.gson.JsonElement) current.get(i++));
            }
        }
    }

    private List<Hud> elements() {
        List<Hud> result = new ArrayList<>();
        for (YinModule module : core.modules()) {
            if (module instanceof Hud) {
                result.add((Hud) module);
            }
        }
        return result;
    }

    /** Os ligados e o escolhido, que fica por cima dos demais. */
    private List<Hud> shown() {
        List<Hud> result = new ArrayList<>();
        for (Hud hud : elements()) {
            if (hud.isEnabled() && hud != selected) {
                result.add(hud);
            }
        }
        if (selected != null) {
            result.add(selected);
        }
        return result;
    }

    private Hud at(int mouseX, int mouseY) {
        if (canvas == null) {
            return null;
        }
        List<Hud> list = shown();
        for (int i = list.size() - 1; i >= 0; i--) {
            Hud hud = list.get(i);
            try {
                int x = hud.x(canvas, width);
                int y = hud.y(canvas, height);
                if (mouseX >= x && mouseX < x + hud.width(canvas) && mouseY >= y && mouseY < y + hud.height(canvas)) {
                    return hud;
                }
            } catch (RuntimeException e) {
                // Um elemento que não pode ser medido agora fica fora do alcance do ponteiro.
            }
        }
        return null;
    }

    private int uiWidth() {
        return Math.round(width / factor);
    }

    private int uiHeight() {
        return Math.round(height / factor);
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        this.canvas = canvas;
        this.width = width;
        this.height = height;
        factor = Scale.factor(core.platform());
        hits.clear();
        // Um arrasto inteiro vira um passo só: nada é registrado antes de o botão soltar.
        if (dragged == null && resized == null) {
            record();
        }
        if (!core.platform().inWorld()) {
            MenuBackground.draw(core.platform(), canvas, width, height, mouseX, mouseY);
        } else {
            canvas.fill(0, 0, width, height, Theme.OVERLAY);
        }
        if (grid) {
            for (int line = 16; line < width; line += 16) {
                canvas.fill(line, 0, 1, height, 0x1CFFFFFF);
            }
            for (int line = 16; line < height; line += 16) {
                canvas.fill(0, line, width, 1, 0x1CFFFFFF);
            }
        }
        if (dragged == null) {
            guideX = Snap.NONE;
            guideY = Snap.NONE;
        }
        if (guideX != Snap.NONE) {
            canvas.fill(Math.min(guideX, width - 1), 0, 1, height, Shapes.alpha(Theme.ACCENT, 0.45F));
        }
        if (guideY != Snap.NONE) {
            canvas.fill(0, Math.min(guideY, height - 1), width, 1, Shapes.alpha(Theme.ACCENT, 0.45F));
        }

        Hud hovered = at(mouseX, mouseY);
        for (Hud hud : shown()) {
            hud.editing(true);
            try {
                int x = hud.x(canvas, width);
                int y = hud.y(canvas, height);
                hud.draw(canvas, width, height);
                if (!hud.isEnabled()) {
                    canvas.fill(x, y, hud.width(canvas), hud.height(canvas), 0x90000000);
                }
                border(x - 1, y - 1, hud.width(canvas) + 2, hud.height(canvas) + 2,
                        hud == selected || group.contains(hud) ? Theme.ACCENT : hud == hovered ? Theme.TEXT_MUTED : Theme.BORDER);
            } catch (RuntimeException e) {
                // Fora de um mundo a falha pode ser só da prévia: o elemento continua ligado.
            }
        }
        if (boxX >= 0) {
            int bx = Math.min(boxX, boxToX);
            int by = Math.min(boxY, boxToY);
            int bw = Math.abs(boxToX - boxX);
            int bh = Math.abs(boxToY - boxY);
            canvas.fill(bx, by, bw, bh, Shapes.alpha(Theme.ACCENT, 0.15F));
            border(bx, by, bw, bh, Theme.ACCENT);
        }
        if (selected != null && dragged == null && group.size() < 2) {
            try {
                int hx = handleX();
                int hy = handleY();
                canvas.fill(hx - 1, hy - 1, HANDLE + 2, HANDLE + 2, 0xFF000000 | Theme.PANEL);
                canvas.fill(hx, hy, HANDLE, HANDLE, Theme.ACCENT);
            } catch (RuntimeException e) {
                // Sem medida, sem alça.
            }
        }
        // Um único rótulo por vez, para nomes não invadirem elementos vizinhos; a barra do escolhido já tem o nome.
        Hud labelled = dragged != null ? dragged : hovered != null ? hovered : selected;
        if (labelled != null && !(labelled == selected && dragged == null)) {
            label(labelled);
        }

        if (dragged == null && resized == null && boxX < 0) {
            canvas.push(0, 0, factor);
            int uiMouseX = Math.round(mouseX / factor);
            int uiMouseY = Math.round(mouseY / factor);
            drawToolbar(uiMouseX, uiMouseY);
            if (listing) {
                drawPanel(uiMouseX, uiMouseY);
            } else if (selected != null && group.size() < 2) {
                drawQuickBar(selected, uiMouseX, uiMouseY);
            }
            canvas.pop();
        }
    }

    /** Barra de ferramentas na base da tela. */
    private void drawToolbar(int mouseX, int mouseY) {
        String snapping = "Alinhar: " + core.appearance().snapName();
        int list = buttonWidth("Elementos");
        int align = buttonWidth(snapping);
        int tidy = buttonWidth("Organizar");
        int menu = buttonWidth("Voltar ao menu");
        int lines = buttonWidth("Grade");
        int mods = buttonWidth("Mods");
        int back = buttonWidth("Desfazer");
        int barWidth = list + align + tidy + menu + lines + mods + back + 8 * Theme.GAP;
        int screen = uiWidth();
        int x = (screen - barWidth) / 2;
        if (listing) {
            // Com o painel aberto, a barra se centraliza no espaço que sobra.
            int free = screen - panelWidth() - 2 * MARGIN;
            x = Math.min(Math.max(MARGIN, (free - barWidth) / 2), screen - barWidth - MARGIN);
        }
        int bottom = uiHeight() - CONTROL - 2 * Theme.GAP - 6;
        // Com um elemento atrás da barra, ela passa para o alto.
        int y = covers(x, bottom, barWidth) ? 6 : bottom;
        Shapes.rounded(canvas, x, y, barWidth, CONTROL + 2 * Theme.GAP, Theme.RADIUS, 0xFF000000 | Theme.PANEL);
        hits.add(new Hit(x, y, barWidth, CONTROL + 2 * Theme.GAP, () -> { }));
        int at = x + Theme.GAP;
        button(at, y + Theme.GAP, list, "Elementos", listing, mouseX, mouseY, () -> {
            listing = !listing;
            selected = null;
            group.clear();
            scroll = 0;
        });
        at += list + Theme.GAP;
        button(at, y + Theme.GAP, align, snapping, false, mouseX, mouseY, () -> core.appearance().cycleSnap());
        at += align + Theme.GAP;
        button(at, y + Theme.GAP, tidy, "Organizar", false, mouseX, mouseY, this::organize);
        at += tidy + Theme.GAP;
        button(at, y + Theme.GAP, menu, "Voltar ao menu", false, mouseX, mouseY,
                () -> core.platform().open(new MenuView(core)));
        at += menu + Theme.GAP;
        button(at, y + Theme.GAP, lines, "Grade", grid, mouseX, mouseY, () -> grid = !grid);
        at += lines + Theme.GAP;
        button(at, y + Theme.GAP, mods, "Mods", false, mouseX, mouseY,
                () -> core.platform().open(new MenuView(core)));
        at += mods + Theme.GAP;
        button(at, y + Theme.GAP, back, "Desfazer", false, mouseX, mouseY, this::undo);
    }

    /** Se algum elemento fica sob a barra quando ela está embaixo (medidas já na escala do menu). */
    private boolean covers(int left, int top, int barWidth) {
        for (Hud hud : shown()) {
            try {
                int x = hud.x(canvas, width);
                if (hud.y(canvas, height) + hud.height(canvas) > top * factor && x < (left + barWidth) * factor
                        && x + hud.width(canvas) > left * factor) {
                    return true;
                }
            } catch (RuntimeException e) {
                // Sem medida, não há o que cobrir.
            }
        }
        return false;
    }

    /** Controles mais usados, ao lado do elemento e sem cobrir a tela. */
    private void drawQuickBar(Hud hud, int mouseX, int mouseY) {
        String name = MenuView.fit(canvas, hud.name(), BAR_NAME);
        String size = hud.scalePercent() + "%";
        int nameWidth = canvas.textWidth(name);
        int sizeWidth = canvas.textWidth("300%");
        int step = CONTROL;
        int more = buttonWidth("Opções");
        int barWidth = nameWidth + sizeWidth + 3 * step + more + Theme.SWITCH_WIDTH + 8 * Theme.GAP + 4;
        int barHeight = CONTROL + 2 * Theme.GAP;
        int center = Math.round((hud.x(canvas, width) + hud.width(canvas) / 2.0F) / factor);
        int below = Math.round((hud.y(canvas, height) + hud.height(canvas)) / factor) + 6;
        int above = Math.round(hud.y(canvas, height) / factor) - barHeight - 6;
        int x = Math.max(2, Math.min(center - barWidth / 2, uiWidth() - barWidth - 2));
        int y = below + barHeight <= uiHeight() - 2 ? below : Math.max(2, above);

        Shapes.rounded(canvas, x, y, barWidth, barHeight, Theme.RADIUS + 3, 0xF2000000 | Theme.PANEL);
        hits.add(new Hit(x, y, barWidth, barHeight, () -> { }));
        int at = x + Theme.GAP + 3;
        int top = y + Theme.GAP;
        canvas.text(name, at, top + 3, hud.isEnabled() ? Theme.TEXT : Theme.TEXT_MUTED, false);
        at += nameWidth + 2 * Theme.GAP;
        button(at, top, step, "-", false, mouseX, mouseY, () -> hud.adjustScale(-1));
        at += step + Theme.GAP;
        canvas.text(size, at + (sizeWidth - canvas.textWidth(size)) / 2, top + 3, Theme.TEXT_MUTED, false);
        at += sizeWidth + Theme.GAP;
        button(at, top, step, "+", false, mouseX, mouseY, () -> hud.adjustScale(1));
        at += step + Theme.GAP;
        toggle(at, top, hud.isEnabled());
        hits.add(new Hit(at, top, Theme.SWITCH_WIDTH, CONTROL, () -> hud.setEnabled(!hud.isEnabled())));
        at += Theme.SWITCH_WIDTH + Theme.GAP;
        button(at, top, more, "Opções", false, mouseX, mouseY, () -> core.platform().open(new MenuView(core, hud)));
        at += more + Theme.GAP;
        button(at, top, step, "x", false, mouseX, mouseY, () -> {
            selected = null;
            group.clear();
        });
    }

    private int panelWidth() {
        return Math.min(PANEL_WIDTH, uiWidth() * 45 / 100);
    }

    /** Lista de elementos, à direita e centrada na altura, como no 1.8.9. */
    private void drawPanel(int mouseX, int mouseY) {
        int panelWidth = panelWidth();
        int rowHeight = CONTROL + 2 * Theme.GAP;
        List<Hud> elements = elements();
        int content = Canvas.FONT_HEIGHT + Theme.PADDING + elements.size() * (rowHeight + Theme.GAP) - Theme.GAP;
        int panelHeight = Math.min(Math.min(PANEL_HEIGHT, uiHeight() - 2 * MARGIN), content + 2 * Theme.PADDING);
        int x = uiWidth() - panelWidth - MARGIN;
        int y = (uiHeight() - panelHeight) / 2;
        // Opaco, para os elementos atrás não atravessarem o texto.
        Shapes.rounded(canvas, x, y, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.BORDER);
        Shapes.rounded(canvas, x + 1, y + 1, panelWidth - 2, panelHeight - 2, Theme.PANEL_RADIUS - 1,
                0xFF000000 | Theme.PANEL);
        int innerX = x + Theme.PADDING;
        int innerY = y + Theme.PADDING;
        int innerWidth = panelWidth - 2 * Theme.PADDING;
        int innerHeight = panelHeight - 2 * Theme.PADDING;
        maxScroll = Math.max(0, content - innerHeight);
        scroll = Math.max(0, Math.min(scroll, maxScroll));

        canvas.clip(innerX, innerY, innerWidth, innerHeight);
        int top = innerY - scroll;
        canvas.text("Elementos do HUD", innerX, top + 2, Theme.TEXT, false);
        int used = Canvas.FONT_HEIGHT + Theme.PADDING;
        for (Hud hud : elements) {
            int rowY = top + used;
            boolean visible = rowY + rowHeight > innerY && rowY < innerY + innerHeight;
            if (visible) {
                boolean hover = inside(mouseX, mouseY, innerX, rowY, innerWidth, rowHeight)
                        && mouseY >= innerY && mouseY < innerY + innerHeight;
                Shapes.rounded(canvas, innerX, rowY, innerWidth, rowHeight, Theme.RADIUS,
                        hover ? Theme.SURFACE_HOVER : Theme.SURFACE);
                String name = MenuView.fit(canvas, hud.name(), innerWidth - Theme.SWITCH_WIDTH - 3 * Theme.PADDING);
                canvas.text(name, innerX + Theme.PADDING, rowY + (rowHeight - 8) / 2,
                        hud.isEnabled() ? Theme.TEXT : Theme.TEXT_MUTED, false);
                int switchX = innerX + innerWidth - Theme.PADDING - Theme.SWITCH_WIDTH;
                toggle(switchX, rowY + (rowHeight - CONTROL) / 2, hud.isEnabled());
                int clipTop = Math.max(rowY, innerY);
                int clipBottom = Math.min(rowY + rowHeight, innerY + innerHeight);
                hits.add(new Hit(innerX, clipTop, innerWidth, clipBottom - clipTop, () -> {
                    // Escolher na lista leva à barra rápida do elemento, ligando-o se preciso.
                    if (!hud.isEnabled()) {
                        hud.setEnabled(true);
                    }
                    selected = hud;
                    group.clear();
                    listing = false;
                }));
                hits.add(new Hit(switchX, clipTop, Theme.SWITCH_WIDTH, clipBottom - clipTop,
                        () -> hud.setEnabled(!hud.isEnabled())));
            }
            used += rowHeight + Theme.GAP;
        }
        canvas.unclip();
        hits.add(new Hit(x, y, panelWidth, panelHeight, () -> { }) {
            @Override
            boolean scrolls() {
                return true;
            }

            @Override
            void scroll(int direction) {
                scroll = Math.max(0, Math.min(maxScroll, scroll - direction * SCROLL_STEP));
            }
        });
    }

    private void label(Hud hud) {
        String text = hud.isEnabled() ? hud.name() : hud.name() + " (OFF)";
        int labelWidth = canvas.textWidth(text) + 6;
        int x = Math.max(0, Math.min(hud.x(canvas, width), width - labelWidth));
        int above = hud.y(canvas, height) - Canvas.FONT_HEIGHT - 4;
        int y = above >= 0 ? above
                : Math.min(height - Canvas.FONT_HEIGHT - 2, hud.y(canvas, height) + hud.height(canvas) + 2);
        Shapes.rounded(canvas, x, y, labelWidth, Canvas.FONT_HEIGHT + 2, 3, 0xFF000000 | Theme.PANEL);
        canvas.text(text, x + 3, y + 2, Theme.TEXT, false);
    }

    private int buttonWidth(String label) {
        return canvas.textWidth(label) + 12;
    }

    private void button(int x, int y, int wide, String label, boolean active, int mouseX, int mouseY,
                        Runnable action) {
        boolean hover = inside(mouseX, mouseY, x, y, wide, CONTROL);
        Shapes.rounded(canvas, x, y, wide, CONTROL, Theme.RADIUS,
                active ? Theme.ACCENT : hover ? Theme.CONTROL_HOVER : Theme.CONTROL);
        canvas.text(label, x + (wide - canvas.textWidth(label)) / 2, y + (CONTROL - 8) / 2 + 1,
                active ? Theme.ON_ACCENT : Theme.TEXT, false);
        hits.add(new Hit(x, y, wide, CONTROL, action));
    }

    /** Chave de liga e desliga, no mesmo desenho do menu. */
    private void toggle(int x, int y, boolean on) {
        int knob = CONTROL - 4;
        Shapes.rounded(canvas, x, y, Theme.SWITCH_WIDTH, CONTROL, CONTROL / 2, on ? Theme.ACCENT : Theme.CONTROL);
        Shapes.rounded(canvas, on ? x + Theme.SWITCH_WIDTH - knob - 2 : x + 2, y + 2, knob, knob, knob / 2,
                Theme.TEXT);
    }

    private void border(int x, int y, int wide, int tall, int argb) {
        canvas.fill(x, y, wide, 1, argb);
        canvas.fill(x, y + tall - 1, wide, 1, argb);
        canvas.fill(x, y, 1, tall, argb);
        canvas.fill(x + wide - 1, y, 1, tall, argb);
    }

    private static boolean inside(int mouseX, int mouseY, int x, int y, int wide, int tall) {
        return mouseX >= x && mouseX < x + wide && mouseY >= y && mouseY < y + tall;
    }

    /** Empilha os elementos ligados no canto direito, um embaixo do outro. */
    private void organize() {
        if (canvas != null) {
            Hud.arrange(elements(), canvas, width, height);
        }
    }

    /** Move o elemento, encaixando nas bordas e no centro da tela e nas bordas dos outros elementos. */
    private void move(int x, int y) {
        guideX = Snap.NONE;
        guideY = Snap.NONE;
        boolean free = core.platform().shiftDown() || core.platform().controlDown() || core.platform().altDown();
        int reach = REACH * core.appearance().snapStrength();
        if (reach > 0 && !free) {
            List<int[]> columns = new ArrayList<>();
            List<int[]> lines = new ArrayList<>();
            for (Hud other : shown()) {
                if (other != dragged && !group.contains(other) && other.width(canvas) > 0 && other.height(canvas) > 0) {
                    columns.add(new int[]{other.x(canvas, width), other.width(canvas)});
                    lines.add(new int[]{other.y(canvas, height), other.height(canvas)});
                }
            }
            Snap.Result horizontal = Snap.axis(x, dragged.width(canvas), width, columns, reach);
            Snap.Result vertical = Snap.axis(y, dragged.height(canvas), height, lines, reach);
            x = horizontal.position;
            y = vertical.position;
            guideX = horizontal.line;
            guideY = vertical.line;
        }
        dragged.moveTo(canvas, x, y, width, height);
    }

    /** Alça no canto de baixo à direita do escolhido. */
    private int handleX() {
        return Math.min(width - HANDLE, selected.x(canvas, width) + selected.width(canvas) - HANDLE / 2);
    }

    private int handleY() {
        return Math.min(height - HANDLE, selected.y(canvas, height) + selected.height(canvas) - HANDLE / 2);
    }

    private boolean onHandle(int mouseX, int mouseY) {
        if (selected == null || canvas == null) {
            return false;
        }
        try {
            return inside(mouseX, mouseY, handleX() - 2, handleY() - 2, HANDLE + 4, HANDLE + 4);
        } catch (RuntimeException e) {
            return false;
        }
    }

    private Hit hitAt(int mouseX, int mouseY) {
        int uiX = Math.round(mouseX / factor);
        int uiY = Math.round(mouseY / factor);
        // As últimas áreas desenhadas ficam por cima: a chave antes da linha, o botão antes da barra.
        for (int i = hits.size() - 1; i >= 0; i--) {
            if (hits.get(i).contains(uiX, uiY) && !hits.get(i).scrolls()) {
                return hits.get(i);
            }
        }
        for (Hit hit : hits) {
            if (hit.contains(uiX, uiY)) {
                return hit;
            }
        }
        return null;
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        Hit hit = hitAt(mouseX, mouseY);
        if (hit != null) {
            if (button == 0) {
                hit.action.run();
            }
            return;
        }
        if (button == 0 && onHandle(mouseX, mouseY)) {
            resized = selected;
            resizeFrom = selected.scale();
            resizeWidth = Math.max(1, mouseX - selected.x(canvas, width));
            return;
        }
        Hud hud = at(mouseX, mouseY);
        if (button == 1) {
            // Botão direito abre as opções do elemento, como no 1.8.9.
            if (hud != null) {
                core.platform().open(new MenuView(core, hud));
            }
            return;
        }
        listing = false;
        if (core.platform().controlDown()) {
            // Ctrl + clique junta ou tira o elemento do grupo, como no Lunar.
            if (hud != null) {
                if (selected != null && group.isEmpty()) {
                    group.add(selected);
                }
                if (!group.remove(hud)) {
                    group.add(hud);
                }
                selected = group.isEmpty() ? null : group.iterator().next();
            }
            return;
        }
        if (hud == null || !group.contains(hud)) {
            group.clear();
        }
        selected = hud;
        dragged = hud;
        lastX = mouseX;
        lastY = mouseY;
        if (hud != null) {
            grabX = mouseX - hud.x(canvas, width);
            grabY = mouseY - hud.y(canvas, height);
        } else if (button == 0) {
            // No vazio, arrastar abre uma caixa que escolhe todos os elementos dentro dela.
            boxX = boxToX = mouseX;
            boxY = boxToY = mouseY;
        }
    }

    /** Escolhe os elementos que a caixa de seleção toca. */
    private void pickBox() {
        int x0 = Math.min(boxX, boxToX);
        int y0 = Math.min(boxY, boxToY);
        int x1 = Math.max(boxX, boxToX);
        int y1 = Math.max(boxY, boxToY);
        group.clear();
        for (Hud hud : shown()) {
            try {
                int x = hud.x(canvas, width);
                int y = hud.y(canvas, height);
                if (x < x1 && x + hud.width(canvas) > x0 && y < y1 && y + hud.height(canvas) > y0) {
                    group.add(hud);
                }
            } catch (RuntimeException e) {
                // Sem medida, fora da caixa.
            }
        }
        selected = group.isEmpty() ? null : group.iterator().next();
        if (group.size() < 2) {
            group.clear();
        }
    }

    /** Move todos os do grupo pela mesma distância, sem alinhar. */
    private void shiftGroup(int dx, int dy) {
        for (Hud hud : group) {
            hud.moveTo(canvas, hud.x(canvas, width) + dx, hud.y(canvas, height) + dy, width, height);
        }
    }

    @Override
    public void drag(int mouseX, int mouseY) {
        if (resized != null) {
            // A escala segue a distância do ponteiro ao canto de cima à esquerda, que fica parado.
            int x = resized.x(canvas, width);
            int y = resized.y(canvas, height);
            resized.scaleTo(resizeFrom * Math.max(1, mouseX - x) / resizeWidth);
            resized.moveTo(canvas, x, y, width, height);
            return;
        }
        if (boxX >= 0) {
            boxToX = mouseX;
            boxToY = mouseY;
            return;
        }
        if (dragged != null && group.size() > 1) {
            shiftGroup(mouseX - lastX, mouseY - lastY);
            lastX = mouseX;
            lastY = mouseY;
            return;
        }
        if (dragged != null) {
            move(mouseX - grabX, mouseY - grabY);
        }
    }

    @Override
    public void release() {
        if (boxX >= 0) {
            if (Math.abs(boxToX - boxX) > 2 || Math.abs(boxToY - boxY) > 2) {
                pickBox();
            }
            boxX = -1;
        }
        dragged = null;
        resized = null;
        guideX = Snap.NONE;
        guideY = Snap.NONE;
    }

    /** As setas movem o escolhido um pixel por vez, para o ajuste fino. */
    @Override
    public boolean key(int code, Key kind) {
        if (core.platform().inWorld() && core.platform().menuKeyDown()) {
            core.platform().open(null);
            return true;
        }
        if (code == KEY_Z && core.platform().controlDown()) {
            undo();
            return true;
        }
        if (selected == null || canvas == null) {
            return false;
        }
        // Com Shift, dez pixels por vez, como no 1.8.9.
        int step = core.platform().shiftDown() ? 10 : 1;
        int dx = kind == Key.LEFT ? -step : kind == Key.RIGHT ? step : 0;
        int dy = kind == Key.UP ? -step : kind == Key.DOWN ? step : 0;
        if (dx == 0 && dy == 0) {
            return false;
        }
        if (group.size() > 1) {
            shiftGroup(dx, dy);
            return true;
        }
        selected.moveTo(canvas, selected.x(canvas, width) + dx, selected.y(canvas, height) + dy, width, height);
        return true;
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        Hit hit = hitAt(mouseX, mouseY);
        if (hit != null) {
            for (Hit each : hits) {
                if (each.scrolls() && each.contains(Math.round(mouseX / factor), Math.round(mouseY / factor))) {
                    each.scroll(direction);
                }
            }
            return;
        }
        Hud hud = at(mouseX, mouseY);
        if (hud != null) {
            hud.adjustScale(direction);
        }
    }

    @Override
    public void closed() {
        for (Hud hud : elements()) {
            hud.editing(false);
        }
        core.flush();
    }

    private static class Hit {
        private final int x;
        private final int y;
        private final int width;
        private final int height;
        private final Runnable action;

        private Hit(int x, int y, int width, int height, Runnable action) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = height;
            this.action = action;
        }

        private boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }

        boolean scrolls() {
            return false;
        }

        void scroll(int direction) {
        }
    }
}
