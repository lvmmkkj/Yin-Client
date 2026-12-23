package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.render.Theme;

import java.util.ArrayList;
import java.util.List;

/** Aviso curto no canto quando um atalho liga ou desliga um módulo. */
public final class Toasts {

    private static final long LIFE = 1800;
    private static final long SLIDE = 180;
    private static final int MAX = 4;
    private static final int HEIGHT = 18;

    private static final class Note {
        private final String name;
        private final boolean on;
        private final long created = System.currentTimeMillis();

        private Note(String name, boolean on) {
            this.name = name;
            this.on = on;
        }
    }

    private final List<Note> notes = new ArrayList<>();

    public void add(String name, boolean on) {
        notes.removeIf(note -> note.name.equals(name));
        notes.add(new Note(name, on));
        if (notes.size() > MAX) {
            notes.remove(0);
        }
    }

    public void draw(Canvas canvas, int screenWidth, int screenHeight) {
        long now = System.currentTimeMillis();
        notes.removeIf(note -> now - note.created >= LIFE);
        int y = screenHeight - 48;
        for (int i = notes.size() - 1; i >= 0; i--) {
            Note note = notes.get(i);
            long age = now - note.created;
            float shown = Math.max(0, Math.min(1, Math.min(age, LIFE - age) / (float) SLIDE));
            String state = note.on ? "ativado" : "desativado";
            int width = canvas.textWidth(note.name + " " + state) + 24;
            int x = screenWidth - Math.round((width + 4) * shown);
            MenuBackground.panel(canvas, x, y, width, HEIGHT, 6, false);
            Shapes.rounded(canvas, x + 7, y + HEIGHT / 2 - 2, 5, 5, 2, note.on ? Theme.ACCENT : Theme.TEXT_MUTED);
            canvas.text(note.name, x + 16, y + 5, Theme.TEXT, false);
            canvas.text(state, x + 16 + canvas.textWidth(note.name + " "), y + 5, Theme.TEXT_MUTED, false);
            y -= HEIGHT + 3;
        }
    }
}
