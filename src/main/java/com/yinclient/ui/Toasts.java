package com.yinclient.ui;

import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Aviso discreto, no canto, quando um módulo é alternado pelo atalho. */
public final class Toasts {

    private static final long LIFE = 1800;
    private static final long SLIDE = 180;
    private static final int MAX = 4;
    private static final int HEIGHT = 18;

    private static final class Note {
        final String name;
        final boolean on;
        final long created = System.currentTimeMillis();

        Note(String name, boolean on) {
            this.name = name;
            this.on = on;
        }
    }

    private final List<Note> notes = new ArrayList<Note>();

    public void add(String name, boolean on) {
        for (Iterator<Note> i = notes.iterator(); i.hasNext(); ) {
            if (i.next().name.equals(name)) {
                i.remove();
            }
        }
        notes.add(new Note(name, on));
        if (notes.size() > MAX) {
            notes.remove(0);
        }
    }

    public void render() {
        if (notes.isEmpty()) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        FontRenderer font = mc.fontRendererObj;
        ScaledResolution screen = new ScaledResolution(mc);
        long now = System.currentTimeMillis();
        int y = screen.getScaledHeight() - 48;
        for (int i = notes.size() - 1; i >= 0; i--) {
            Note note = notes.get(i);
            long age = now - note.created;
            if (age >= LIFE) {
                notes.remove(i);
                continue;
            }
            float shown = Math.max(0, Math.min(1, Math.min(age, LIFE - age) / (float) SLIDE));
            String state = note.on ? "ativado" : "desativado";
            int width = font.getStringWidth(note.name + " " + state) + 24;
            int x = screen.getScaledWidth() - Math.round((width + 4) * shown);
            RenderUtils.roundedRect(x, y, width, HEIGHT, Theme.RADIUS, Motion.fade(0xF0000000 | Theme.PANEL, shown));
            RenderUtils.circle(x + 9, y + HEIGHT / 2.0F, 2.5F,
                    Motion.fade(note.on ? Theme.ACCENT : Theme.TEXT_MUTED, shown));
            GlStateManager.enableBlend();
            GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
            // Abaixo de 4, o FontRenderer do 1.8 trata o texto como opaco.
            int alpha = Math.max(8, Math.round(255 * shown)) << 24;
            font.drawString(note.name, x + 16, y + 5, alpha | Theme.TEXT & 0x00FFFFFF);
            font.drawString(state, x + 16 + font.getStringWidth(note.name + " "), y + 5,
                    alpha | Theme.TEXT_MUTED & 0x00FFFFFF);
            y -= HEIGHT + 3;
        }
        GlStateManager.color(1, 1, 1, 1);
    }
}
