package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.moderno.module.Hud;
import com.yinclient.moderno.module.YinModule;
import com.yinclient.render.Theme;

/** Arraste para mover e use a roda do mouse para mudar o tamanho. */
public final class HudEditorView implements View {

    private static final String HELP = "Arraste para mover. A roda muda o tamanho. Esc sai.";

    private final YinCore core;
    private Canvas canvas;
    private int width;
    private int height;
    private Hud dragged;
    private int grabX;
    private int grabY;

    public HudEditorView(YinCore core) {
        this.core = core;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        this.canvas = canvas;
        this.width = width;
        this.height = height;
        // Fora de um mundo não há jogo por baixo: usa o fundo da tela inicial, em vez de um preto sólido.
        if (!core.platform().inWorld()) {
            MenuBackground.draw(canvas, width, height, mouseX, mouseY);
        }
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        String help = MenuView.fit(canvas, HELP, width - 8);
        canvas.text(help, (width - canvas.textWidth(help)) / 2, height / 3, Theme.TEXT, false);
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

    @Override
    public void click(int mouseX, int mouseY, int button) {
        dragged = button == 0 ? at(mouseX, mouseY) : null;
        if (dragged != null) {
            grabX = mouseX - dragged.x(canvas, width);
            grabY = mouseY - dragged.y(canvas, height);
        }
    }

    @Override
    public void drag(int mouseX, int mouseY) {
        if (dragged != null) {
            dragged.moveTo(canvas, mouseX - grabX, mouseY - grabY, width, height);
        }
    }

    @Override
    public void release() {
        dragged = null;
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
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
}
