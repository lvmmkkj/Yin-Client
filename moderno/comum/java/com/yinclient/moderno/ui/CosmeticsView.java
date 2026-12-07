package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.impl.visual.cosmetics.Outfit;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.module.impl.visual.cosmetics.Slot;
import com.yinclient.module.impl.visual.cosmetics.YinCosmetics;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Catálogo de cosméticos com uma prévia do personagem que gira. */
public final class CosmeticsView implements View {

    private static final int HEADER = 22;
    private static final int PREVIEW = 138;
    private static final int ROW = 15;
    private static final int[] SWATCHES = {0xFFECEEF4, 0xFF23252E, 0xFF8B7BFF, 0xFF4F8BFF, 0xFF4CD3F0, 0xFFF272B6,
            0xFFE5484D, 0xFFF29A4B, 0xFFF5C84C, 0xFF9B6B4A};

    private final Platform platform;
    private final YinCosmetics cosmetics;
    private final List<Hit> hits = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private Slot slot = Slot.CAPE;
    private float yaw = 200;
    private boolean dragging;
    private float factor = 1;
    private int lastX;
    private int offset;
    private int visible = 1;
    private int outfit = -1;
    private boolean autoSpin = true;
    private Picture preview;
    private float previewYaw = Float.NaN;
    private long previewAt;
    private int previewWidth;
    private int previewHeight;

    public CosmeticsView(Platform platform, YinCosmetics cosmetics) {
        this.platform = platform;
        this.cosmetics = cosmetics;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        factor = Scale.factor(platform);
        canvas.push(0, 0, factor);
        draw(canvas, Math.round(width / factor), Math.round(height / factor), Math.round(mouseX / factor),
                Math.round(mouseY / factor));
        canvas.pop();
    }

    private void draw(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int panelWidth = Math.min(420, width - 16);
        int panelHeight = Math.min(262, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        Shapes.rounded(canvas, left, top, PREVIEW, panelHeight, Theme.PANEL_RADIUS, Theme.SIDEBAR);
        canvas.text("Cosméticos", left + 8, top + 8, Theme.ACCENT, true);
        int use = 44;
        buttonTall(canvas, left + PREVIEW - use - 6, top + 6, use, 15, "Usar", cosmetics.isEnabled(), mouseX, mouseY,
                () -> cosmetics.setEnabled(!cosmetics.isEnabled()));

        drawPreview(canvas, left, top + HEADER, PREVIEW, panelHeight - HEADER - 40);
        int bottom = top + panelHeight - 18;
        int third = (PREVIEW - 8 - 4) / 3;
        button(canvas, left + 4, bottom, third, "Frente", false, mouseX, mouseY, () -> yaw = 180);
        button(canvas, left + 6 + third, bottom, third, "Costas", false, mouseX, mouseY, () -> yaw = 0);
        button(canvas, left + 8 + 2 * third, bottom, PREVIEW - 8 - 2 * third - 4, autoSpin ? "Girar" : "Parado",
                autoSpin, mouseX, mouseY, () -> autoSpin = !autoSpin);

        int x = left + PREVIEW + 8;
        int inner = panelWidth - PREVIEW - 16;
        int y = top + 6;
        Slot[] slots = Slot.values();
        int tab = (inner - (slots.length - 1) * 2) / slots.length;
        for (int i = 0; i < slots.length; i++) {
            Slot each = slots[i];
            button(canvas, x + i * (tab + 2), y, tab, each.title(), each == slot, mouseX, mouseY, () -> {
                slot = each;
                offset = 0;
            });
        }
        y += 20;

        int footer = 16 + 4 + 14 + 4 + 16 + 2 + 15 + 2 + 15;
        int listHeight = Math.max(ROW, top + panelHeight - 6 - footer - y);
        int columns = inner >= 240 ? 3 : 2;
        int cell = (inner - (columns - 1) * 3) / columns;
        int lines = (slot.count() + columns - 1) / columns;
        // Poucas linhas esticam até ocupar a lista, em vez de deixar um vão antes das cores.
        int rowHeight = lines > 0 ? Math.min(ROW + 6, Math.max(ROW, listHeight / lines)) : ROW;
        visible = Math.max(1, listHeight / rowHeight);
        offset = Math.max(0, Math.min(offset, lines - visible));
        for (int line = offset; line < lines && line < offset + visible; line++) {
            for (int c = 0; c < columns; c++) {
                int index = line * columns + c;
                if (index >= slot.count()) {
                    break;
                }
                buttonTall(canvas, x + c * (cell + 3), y + (line - offset) * rowHeight, cell, rowHeight - 1,
                        slot.option(index), cosmetics.chosen(slot) == index, mouseX, mouseY,
                        () -> cosmetics.choose(slot, index));
            }
        }
        if (lines > visible) {
            int track = visible * rowHeight - 2;
            int thumb = Math.max(8, track * visible / lines);
            canvas.fill(x + inner + 2, y, 2, track, Theme.CONTROL);
            canvas.fill(x + inner + 2, y + (track - thumb) * offset / Math.max(1, lines - visible), 2, thumb, Theme.ACCENT);
        }
        drawFooter(canvas, x, top + panelHeight - 6 - footer + 2 + 4, inner, mouseX, mouseY);
    }

    private void drawFooter(Canvas canvas, int x, int y, int inner, int mouseX, int mouseY) {

        ColorSetting paint = cosmetics.paint(slot);
        int size = Math.min(14, (inner - 11 * 2) / 11);
        for (int i = 0; i < SWATCHES.length; i++) {
            int color = SWATCHES[i];
            int sx = x + i * (size + 2);
            boolean on = !paint.isRainbow() && (paint.get() | 0xFF000000) == color;
            Shapes.rounded(canvas, sx - 1, y - 1, size + 2, size + 2, 2, on ? Theme.TEXT : Theme.CONTROL);
            Shapes.rounded(canvas, sx, y, size, size, 2, color);
            hits.add(new Hit(sx, y, size, size, () -> {
                paint.setRainbow(false);
                paint.set(color);
            }));
        }
        int rx = x + SWATCHES.length * (size + 2);
        for (int i = 0; i < size; i++) {
            canvas.fill(rx + i, y, 1, size, 0xFF000000 | java.awt.Color.HSBtoRGB(i / (float) size, 0.7F, 1.0F));
        }
        if (paint.isRainbow()) {
            canvas.fill(rx - 1, y - 1, size + 2, 1, Theme.TEXT);
            canvas.fill(rx - 1, y + size, size + 2, 1, Theme.TEXT);
        }
        hits.add(new Hit(rx, y, size, size, () -> paint.setRainbow(!paint.isRainbow())));
        y += size + 6;

        int half = (inner - 4) / 2;
        Outfit[] outfits = Outfit.values();
        String set = outfit < 0 ? "Conjuntos prontos" : "Conjunto: " + outfits[outfit].title();
        button(canvas, x, y, half, set, false, mouseX, mouseY, () -> {
            outfit = (outfit + 1) % outfits.length;
            cosmetics.wear(outfits[outfit]);
        });
        button(canvas, x + half + 4, y, inner - half - 4, "Sortear", false, mouseX, mouseY, cosmetics::roll);
        y += ROW + 2;
        com.yinclient.setting.ModeSetting effect = cosmetics.effect(slot);
        button(canvas, x, y, half, "Cor: " + effect.get(), false, mouseX, mouseY, effect::cycle);
        com.yinclient.setting.NumberSetting adjust = cosmetics.adjust(slot);
        int step = 22;
        button(canvas, x + half + 4, y, step, "-", false, mouseX, mouseY, () -> nudge(adjust, -1));
        button(canvas, x + inner - step, y, step, "+", false, mouseX, mouseY, () -> nudge(adjust, 1));
        String label = adjust.getName().replace(" (%)", "");
        int mid = inner - half - 4 - 2 * step;
        String shown = MenuView.fit(canvas, label.length() > 0 ? label.split(" ")[0] + " " + format(adjust.get()) : "", mid);
        canvas.text(shown, x + half + 4 + step + (mid - canvas.textWidth(shown)) / 2, y + 3, Theme.TEXT_MUTED, false);
        y += ROW + 2;
        button(canvas, x, y, inner, "Tirar tudo", false, mouseX, mouseY, cosmetics::clear);
    }

    private static void nudge(com.yinclient.setting.NumberSetting setting, int direction) {
        double value = setting.get() + direction * setting.getStep();
        setting.set(Math.max(setting.getMin(), Math.min(setting.getMax(), value)));
    }

    private static String format(double value) {
        return value == Math.rint(value) ? Long.toString(Math.round(value)) : Double.toString(value);
    }

    private void drawPreview(Canvas canvas, int x, int y, int width, int height) {
        if (!dragging && autoSpin) {
            yaw = (yaw + 0.6F) % 360;
        }
        float age = (System.currentTimeMillis() - opened) / 50.0F;
        List<float[]> quads = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        collect(figure(), quads, colors);
        Recorder worn = cosmetics.preview(age);
        if (worn != null) {
            collect(worn, quads, colors);
        }
        float scale = Math.min(width / 3.0F, height / 2.25F);
        float cx = width / 2.0F;
        float cy = height * 0.5F - 0.45F * scale;
        // Refaz a imagem só quando gira, quando a animação avança ou a cada 50 ms, para não pesar no quadro.
        long now = System.currentTimeMillis();
        if (preview == null || Math.abs(yaw - previewYaw) > 0.01F || now - previewAt >= 50
                || width != previewWidth || height != previewHeight) {
            try {
                byte[] png = SoftFigure.render(quads, colors, yaw, width, height, scale, cx, cy);
                Picture fresh = platform.picture(png);
                if (preview != null) {
                    preview.release();
                }
                preview = fresh;
                previewYaw = yaw;
                previewAt = now;
                previewWidth = width;
                previewHeight = height;
            } catch (IOException | RuntimeException e) {
                System.err.println("[Yin Client] Não foi possível desenhar a prévia: " + e.getMessage());
            }
        }
        if (preview != null) {
            canvas.picture(preview, x, y, width, height);
        }
    }

    private static void collect(Recorder recorder, List<float[]> quads, List<Integer> colors) {
        float[] all = recorder.positions();
        for (int i = 0; i < recorder.quads(); i++) {
            float[] quad = new float[12];
            System.arraycopy(all, i * 12, quad, 0, 12);
            quads.add(quad);
            colors.add(recorder.color(i));
        }
    }

    /** O personagem sem skin: caixas de cabeça, corpo, braços e pernas, no mesmo espaço dos cosméticos. */
    private static Recorder figure() {
        Recorder r = new Recorder();
        int skin = 0xFFC99A78;
        box(r, -0.25, -0.5, -0.25, 0.25, 0, 0.25, skin);
        box(r, -0.25, 0, -0.125, 0.25, 0.75, 0.125, 0xFF3F8FC4);
        box(r, 0.25, 0, -0.125, 0.5, 0.75, 0.125, skin);
        box(r, -0.5, 0, -0.125, -0.25, 0.75, 0.125, skin);
        box(r, 0, 0.75, -0.125, 0.25, 1.5, 0.125, 0xFF3A3F8C);
        box(r, -0.25, 0.75, -0.125, 0, 1.5, 0.125, 0xFF3A3F8C);
        // Olhos na frente do rosto, para dar para ver para onde ele olha.
        r.quad(0xFF23252E, -0.17, -0.3, -0.252, -0.07, -0.3, -0.252, -0.07, -0.2, -0.252, -0.17, -0.2, -0.252);
        r.quad(0xFF23252E, 0.07, -0.3, -0.252, 0.17, -0.3, -0.252, 0.17, -0.2, -0.252, 0.07, -0.2, -0.252);
        return r;
    }

    private static void box(Recorder r, double x0, double y0, double z0, double x1, double y1, double z1, int argb) {
        r.quad(argb, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0);
        r.quad(argb, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1);
        r.quad(argb, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0);
        r.quad(argb, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0);
        r.quad(argb, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1);
        r.quad(argb, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1);
    }

    /** Projeção sem perspectiva, com o brilho decidido pela inclinação da face. */
    private static void fillQuad(Canvas canvas, float[] p, int argb, float cx, float cy, float scale, int clipX,
                                 int clipY, int clipWidth, int clipHeight) {
        float ux = p[3] - p[0];
        float uy = p[4] - p[1];
        float uz = p[5] - p[2];
        float vx = p[9] - p[0];
        float vy = p[10] - p[1];
        float vz = p[11] - p[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        float light = 0.75F;
        if (length > 1e-6F) {
            light = 0.55F + 0.45F * Math.abs((nx * 0.35F + ny * 0.5F - nz * 0.8F) / length);
        }
        int a = argb >>> 24;
        int color = a << 24 | Math.min(255, Math.round((argb >> 16 & 255) * light)) << 16
                | Math.min(255, Math.round((argb >> 8 & 255) * light)) << 8
                | Math.min(255, Math.round((argb & 255) * light));
        float[] sx = new float[4];
        float[] sy = new float[4];
        float minY = Float.MAX_VALUE;
        float maxY = -Float.MAX_VALUE;
        for (int v = 0; v < 4; v++) {
            sx[v] = cx + p[v * 3] * scale;
            sy[v] = cy + p[v * 3 + 1] * scale;
            minY = Math.min(minY, sy[v]);
            maxY = Math.max(maxY, sy[v]);
        }
        int from = Math.max(clipY, (int) Math.ceil(minY - 0.5F));
        int to = Math.min(clipY + clipHeight - 1, (int) Math.floor(maxY - 0.5F));
        for (int row = from; row <= to; row++) {
            float y = row + 0.5F;
            float lo = Float.MAX_VALUE;
            float hi = -Float.MAX_VALUE;
            for (int e = 0; e < 4; e++) {
                int n = (e + 1) % 4;
                float y0 = sy[e];
                float y1 = sy[n];
                if (y0 == y1 || y < Math.min(y0, y1) || y > Math.max(y0, y1)) {
                    continue;
                }
                float cross = sx[e] + (sx[n] - sx[e]) * (y - y0) / (y1 - y0);
                lo = Math.min(lo, cross);
                hi = Math.max(hi, cross);
            }
            if (lo > hi) {
                continue;
            }
            int start = Math.max(clipX, Math.round(lo));
            int end = Math.min(clipX + clipWidth, Math.round(hi));
            if (end > start) {
                canvas.fill(start, row, end - start, 1, color);
            }
        }
    }

    private void button(Canvas canvas, int x, int y, int width, String label, boolean active, int mouseX, int mouseY,
                        Runnable action) {
        buttonTall(canvas, x, y, width, ROW - 1, label, active, mouseX, mouseY, action);
    }

    private void buttonTall(Canvas canvas, int x, int y, int width, int height, String label, boolean active,
                            int mouseX, int mouseY, Runnable action) {
        Hit hit = new Hit(x, y, width, height, action);
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS,
                active ? Theme.ACCENT : hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = MenuView.fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + (height - 8) / 2,
                active ? Theme.ON_ACCENT : Theme.TEXT, false);
        hits.add(hit);
    }

    private static final class Hit {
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
    }

    @Override
    public void click(int rawX, int rawY, int button) {
        int mouseX = Math.round(rawX / factor);
        int mouseY = Math.round(rawY / factor);
        for (Hit hit : hits) {
            if (button == 0 && hit.contains(mouseX, mouseY)) {
                hit.action.run();
                return;
            }
        }
        dragging = true;
        lastX = mouseX;
    }

    @Override
    public void drag(int rawX, int rawY) {
        int mouseX = Math.round(rawX / factor);
        if (dragging) {
            yaw = (yaw - (mouseX - lastX) * 1.5F + 360) % 360;
            lastX = mouseX;
        }
    }

    @Override
    public void release() {
        dragging = false;
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset = Math.max(0, offset - direction);
    }
}
