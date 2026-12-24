package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.render.Theme;

import java.util.List;

/** Área clicável de uma tela, refeita a cada quadro. */
final class Hit {
    final int x;
    final int y;
    final int width;
    final int height;
    final Runnable action;

    Hit(int x, int y, int width, int height, Runnable action) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
        this.action = action;
    }

    boolean contains(int mouseX, int mouseY) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /** Botão simples com o rótulo no meio, já registrado como área clicável. */
    static void button(List<Hit> hits, Canvas canvas, int x, int y, int width, String label, int mouseX,
                       int mouseY, Runnable action) {
        Hit hit = new Hit(x, y, width, 16, action);
        Shapes.rounded(canvas, x, y, width, 16, 6, hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = MenuView.fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + 4, Theme.TEXT, false);
        hits.add(hit);
    }

    /** Executa a primeira área sob o cursor, com o botão esquerdo. */
    static void click(List<Hit> hits, int mouseX, int mouseY, int button) {
        for (Hit hit : hits) {
            if (button == 0 && hit.contains(mouseX, mouseY)) {
                hit.action.run();
                return;
            }
        }
    }
}
