package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.module.Hud;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.render.Theme;

import java.util.ArrayList;
import java.util.List;

/**
 * Editor dos elementos do HUD. Arraste para mover e use a roda para mudar o tamanho. O painel
 * da esquerda liga e desliga elementos; a barra de cima organiza, alinha e volta ao menu.
 */
public final class HudEditorView implements View {

    private static final String HELP = "Arraste para mover. A roda muda o tamanho. Esc sai.";
    private static final int BAR = 18;
    private static final int PANEL_WIDTH = 170;
    private static final int PANEL_ROW = 17;
    private static final int SNAP = 6;

    private final YinCore core;
    private final List<Hit> hits = new ArrayList<>();
    private Canvas canvas;
    private int width;
    private int height;
    private Hud dragged;
    private int grabX;
    private int grabY;
    private boolean panel = true;
    private boolean snap = true;
    private int panelOffset;

    public HudEditorView(YinCore core) {
        this.core = core;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        this.canvas = canvas;
        this.width = width;
        this.height = height;
        hits.clear();
        // Fora de um mundo não há jogo por baixo: usa o fundo da tela inicial, em vez de um preto sólido.
        if (!core.platform().inWorld()) {
            MenuBackground.draw(canvas, width, height, mouseX, mouseY);
        }
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        // Com o painel aberto, a ajuda fica à direita dele para não ser coberta.
        int left = panel ? PANEL_WIDTH + 16 : 8;
        String help = MenuView.fit(canvas, HELP, width - left - 8);
        canvas.text(help, left + (width - left - canvas.textWidth(help)) / 2, height / 3, Theme.TEXT, false);
        drawToolbar(mouseX, mouseY);
        if (panel) {
            drawPanel(mouseX, mouseY);
        }
        Hud hovered = dragged != null ? dragged : at(mouseX, mouseY);
        // O HUD do jogo continua desenhado por baixo; aqui entram só os contornos.
        for (YinModule module : core.modules()) {
            if (module.isEnabled() && module instanceof Hud) {
                Hud hud = (Hud) module;
                hud.editing(true);
                outline(hud.x(canvas, width), hud.y(canvas, height), hud.width(canvas), hud.height(canvas),
                        hud == hovered ? Theme.ACCENT : 0x60FFFFFF);
            }
        }
    }

    private void drawToolbar(int mouseX, int mouseY) {
        String[] labels = {"Elementos", snap ? "Alinhar: Sutil" : "Alinhar: Livre", "Organizar", "Voltar ao menu"};
        int[] widths = new int[labels.length];
        int total = -4;
        for (int i = 0; i < labels.length; i++) {
            widths[i] = canvas.textWidth(labels[i]) + 16;
            total += widths[i] + 4;
        }
        int x = (width - total) / 2;
        Runnable[] actions = {
                () -> panel = !panel,
                () -> snap = !snap,
                this::organize,
                () -> core.platform().open(new MenuView(core))
        };
        boolean[] active = {panel, snap, false, false};
        for (int i = 0; i < labels.length; i++) {
            button(x, 8, widths[i], labels[i], active[i], mouseX, mouseY, actions[i]);
            x += widths[i] + 4;
        }
    }

    private void drawPanel(int mouseX, int mouseY) {
        int x = 8;
        int y = 8 + BAR + 6;
        int bottom = height - 8;
        canvas.fill(x, y, PANEL_WIDTH, bottom - y, Theme.PANEL);
        canvas.text("Elementos do HUD", x + 6, y + 5, Theme.TEXT, false);
        y += 20;
        List<Hud> elements = new ArrayList<>();
        for (YinModule module : core.modules()) {
            if (module instanceof Hud) {
                elements.add((Hud) module);
            }
        }
        int visible = Math.max(1, (bottom - y) / PANEL_ROW);
        panelOffset = Math.max(0, Math.min(panelOffset, elements.size() - visible));
        for (int i = panelOffset; i < elements.size() && i < panelOffset + visible; i++) {
            Hud hud = elements.get(i);
            int rowY = y + (i - panelOffset) * PANEL_ROW;
            boolean hover = mouseX >= x && mouseX < x + PANEL_WIDTH && mouseY >= rowY && mouseY < rowY + PANEL_ROW;
            canvas.fill(x + 2, rowY, PANEL_WIDTH - 4, PANEL_ROW - 2, hover ? Theme.SURFACE_HOVER : Theme.SURFACE);
            boolean on = hud.isEnabled();
            canvas.fill(x + 8, rowY + 4, 9, 9, on ? Theme.ACCENT : Theme.CONTROL);
            canvas.text(MenuView.fit(canvas, hud.name(), PANEL_WIDTH - 30), x + 22, rowY + 4,
                    on ? Theme.TEXT : Theme.TEXT_MUTED, false);
            hits.add(new Hit(x, rowY, PANEL_WIDTH, PANEL_ROW - 2, () -> hud.setEnabled(!hud.isEnabled())));
        }
        hits.add(new Hit(x, y, PANEL_WIDTH, visible * PANEL_ROW, () -> { }) {
            @Override
            boolean scrolls() {
                return true;
            }

            @Override
            void scroll(int direction) {
                panelOffset = Math.max(0, panelOffset - direction);
            }
        });
    }

    private void button(int x, int y, int wide, String label, boolean active, int mouseX, int mouseY,
                        Runnable action) {
        Hit hit = new Hit(x, y, wide, BAR, action);
        boolean hover = hit.contains(mouseX, mouseY);
        canvas.fill(x, y, wide, BAR, active ? Theme.ACCENT : hover ? Theme.CONTROL_HOVER : Theme.CONTROL);
        canvas.text(label, x + (wide - canvas.textWidth(label)) / 2, y + 5,
                active ? Theme.ON_ACCENT : Theme.TEXT, false);
        hits.add(hit);
    }

    private void outline(int x, int y, int wide, int tall, int argb) {
        canvas.fill(x, y, wide, 1, argb);
        canvas.fill(x, y + tall - 1, wide, 1, argb);
        canvas.fill(x, y, 1, tall, argb);
        canvas.fill(x + wide - 1, y, 1, tall, argb);
    }

    /** O elemento desenhado por último sob o ponteiro. */
    private Hud at(int mouseX, int mouseY) {
        if (canvas == null) {
            return null;
        }
        Hud found = null;
        for (YinModule module : core.modules()) {
            if (module.isEnabled() && module instanceof Hud) {
                Hud hud = (Hud) module;
                int x = hud.x(canvas, width);
                int y = hud.y(canvas, height);
                if (mouseX >= x && mouseX < x + hud.width(canvas) && mouseY >= y && mouseY < y + hud.height(canvas)) {
                    found = hud;
                }
            }
        }
        return found;
    }

    /** Empilha os elementos ligados no canto direito, um embaixo do outro. */
    private void organize() {
        int y = 8;
        for (YinModule module : core.modules()) {
            if (module.isEnabled() && module instanceof Hud) {
                Hud hud = (Hud) module;
                hud.moveTo(canvas, width - hud.width(canvas) - 8, y, width, height);
                y += hud.height(canvas) + 4;
            }
        }
    }

    /** Encaixa numa borda ou no centro da tela quando estiver perto, se o alinhamento estiver ligado. */
    private int snapAxis(int position, int screen, int size) {
        if (!snap) {
            return position;
        }
        int[] targets = {0, (screen - size) / 2, screen - size};
        for (int target : targets) {
            if (Math.abs(position - target) <= SNAP) {
                return target;
            }
        }
        return position;
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        if (button == 0) {
            for (Hit hit : hits) {
                if (hit.contains(mouseX, mouseY)) {
                    hit.action.run();
                    return;
                }
            }
        }
        dragged = button == 0 ? at(mouseX, mouseY) : null;
        if (dragged != null) {
            grabX = mouseX - dragged.x(canvas, width);
            grabY = mouseY - dragged.y(canvas, height);
        }
    }

    @Override
    public void drag(int mouseX, int mouseY) {
        if (dragged != null) {
            int x = snapAxis(mouseX - grabX, width, dragged.width(canvas));
            int y = snapAxis(mouseY - grabY, height, dragged.height(canvas));
            dragged.moveTo(canvas, x, y, width, height);
        }
    }

    @Override
    public void release() {
        dragged = null;
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        for (Hit hit : hits) {
            if (hit.scrolls() && hit.contains(mouseX, mouseY)) {
                hit.scroll(direction);
                return;
            }
        }
        Hud hud = at(mouseX, mouseY);
        if (hud != null) {
            hud.adjustScale(direction);
        }
    }

    @Override
    public void closed() {
        for (YinModule module : core.modules()) {
            if (module instanceof Hud) {
                ((Hud) module).editing(false);
            }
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
