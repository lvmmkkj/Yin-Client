package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.module.impl.visual.cosmetics.Outfit;
import com.yinclient.module.impl.visual.cosmetics.Recorder;
import com.yinclient.module.impl.visual.cosmetics.Slot;
import com.yinclient.module.impl.visual.cosmetics.YinCosmetics;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;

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
    private int lastX;
    private int offset;
    private int visible = 1;
    private int outfit = -1;
    private boolean imageTab;
    private String status = "";
    private boolean choosing;

    public CosmeticsView(Platform platform, YinCosmetics cosmetics) {
        this.platform = platform;
        this.cosmetics = cosmetics;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int panelWidth = Math.min(420, width - 16);
        int panelHeight = Math.min(236, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        canvas.fill(left, top, panelWidth, panelHeight, Theme.PANEL);
        canvas.fill(left, top, PREVIEW, panelHeight, Theme.SIDEBAR);
        canvas.text("COSMÉTICOS", left + 8, top + 8, Theme.ACCENT, true);

        drawPreview(canvas, left, top + HEADER, PREVIEW, panelHeight - HEADER - 22);
        int bottom = top + panelHeight - 18;
        button(canvas, left + 4, bottom, PREVIEW - 8, cosmetics.isEnabled() ? "Cosméticos: ligados" : "Cosméticos: desligados",
                cosmetics.isEnabled(), mouseX, mouseY, () -> cosmetics.setEnabled(!cosmetics.isEnabled()));

        int x = left + PREVIEW + 8;
        int inner = panelWidth - PREVIEW - 16;
        int y = top + 6;
        Slot[] slots = Slot.values();
        int tab = (inner - slots.length * 2) / (slots.length + 1);
        for (int i = 0; i < slots.length; i++) {
            Slot each = slots[i];
            button(canvas, x + i * (tab + 2), y, tab, each.title(), !imageTab && each == slot, mouseX, mouseY, () -> {
                slot = each;
                imageTab = false;
                offset = 0;
            });
        }
        button(canvas, x + slots.length * (tab + 2), y, tab, "Imagem", imageTab, mouseX, mouseY, () -> {
            imageTab = true;
            offset = 0;
        });
        y += 20;

        int footer = 16 + 4 + 14 + 4 + 16;
        int listHeight = Math.max(ROW, top + panelHeight - 6 - footer - y);
        if (imageTab) {
            drawImages(canvas, x, y, inner, listHeight, mouseX, mouseY);
            drawFooter(canvas, x, top + panelHeight - 6 - footer + 2 + 4, inner, mouseX, mouseY);
            return;
        }
        int columns = inner >= 240 ? 3 : 2;
        int cell = (inner - (columns - 1) * 3) / columns;
        visible = Math.max(1, listHeight / ROW);
        int lines = (slot.count() + columns - 1) / columns;
        offset = Math.max(0, Math.min(offset, lines - visible));
        for (int line = offset; line < lines && line < offset + visible; line++) {
            for (int c = 0; c < columns; c++) {
                int index = line * columns + c;
                if (index >= slot.count()) {
                    break;
                }
                button(canvas, x + c * (cell + 3), y + (line - offset) * ROW, cell, slot.option(index),
                        cosmetics.chosen(slot) == index, mouseX, mouseY, () -> cosmetics.choose(slot, index));
            }
        }
        if (lines > visible) {
            int track = visible * ROW - 2;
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
            canvas.fill(sx - 1, y - 1, size + 2, size + 2, on ? Theme.TEXT : Theme.CONTROL);
            canvas.fill(sx, y, size, size, color);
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
        String set = outfit < 0 ? "Conjuntos" : outfits[outfit].title();
        button(canvas, x, y, half, "Conjunto: " + set, false, mouseX, mouseY, () -> {
            outfit = (outfit + 1) % outfits.length;
            cosmetics.wear(outfits[outfit]);
        });
        button(canvas, x + half + 4, y, inner - half - 4, "Sortear um visual", false, mouseX, mouseY, cosmetics::roll);
        canvas.text("Tamanhos e efeitos: Mods do Yin Client > Cosmetics", x, y + 20, Theme.TEXT_MUTED, false);
    }

    private void drawImages(Canvas canvas, int x, int y, int inner, int height, int mouseX, int mouseY) {
        com.yinclient.module.impl.visual.cosmetics.CosmeticAccess access = cosmetics.access();
        if (access.isSuspended()) {
            canvas.text("Cosméticos suspensos nesta instalação.", x, y + 2, Theme.DANGER, false);
            return;
        }
        if (!access.acceptedRules()) {
            int line = y;
            for (String text : wrap(canvas, com.yinclient.module.impl.visual.cosmetics.CosmeticAccess.RULES, inner)) {
                canvas.text(text, x, line, Theme.TEXT_MUTED, false);
                line += 10;
            }
            button(canvas, x, line + 4, Math.min(inner, 140), "Li e aceito as regras", false, mouseX, mouseY,
                    access::acceptRules);
            return;
        }
        com.yinclient.module.impl.visual.cosmetics.CapeFiles files = cosmetics.files();
        int half = (inner - 4) / 2;
        button(canvas, x, y, half, choosing ? "Escolhendo..." : "Escolher imagem...", false, mouseX, mouseY, this::pick);
        button(canvas, x + half + 4, y, inner - half - 4, "Abrir a pasta", false, mouseX, mouseY,
                () -> platform.openFile(files.folder().toPath()));
        int top = y + ROW + 2;
        java.util.List<String> names = files.names();
        int rows = Math.max(1, (height - ROW * 2 - 4) / ROW);
        int cell = (inner - 3) / 2;
        int lines = (names.size() + 1) / 2;
        offset = Math.max(0, Math.min(offset, lines - rows));
        for (int line = offset; line < lines && line < offset + rows; line++) {
            for (int c = 0; c < 2; c++) {
                int index = line * 2 + c;
                if (index >= names.size()) {
                    break;
                }
                String name = names.get(index);
                button(canvas, x + c * (cell + 3), top + (line - offset) * ROW, cell, name.replaceAll("\\.[^.]*$", ""),
                        name.equals(cosmetics.capeImage()), mouseX, mouseY, () -> cosmetics.useImage(name));
            }
        }
        if (names.isEmpty()) {
            canvas.text("Nenhuma imagem ainda.", x, top + 3, Theme.TEXT_MUTED, false);
        }
        int bottom = top + rows * ROW;
        if (!cosmetics.capeImage().isEmpty()) {
            button(canvas, x, bottom, inner, "Voltar à capa do client", false, mouseX, mouseY, cosmetics::clearImage);
        } else {
            canvas.text(MenuView.fit(canvas, status, inner), x, bottom + 3, Theme.TEXT_MUTED, false);
        }
    }

    private static java.util.List<String> wrap(Canvas canvas, String text, int width) {
        java.util.List<String> lines = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            String next = current.length() == 0 ? word : current + " " + word;
            if (canvas.textWidth(next) > width && current.length() > 0) {
                lines.add(current.toString());
                current = new StringBuilder(word);
            } else {
                current = new StringBuilder(next);
            }
        }
        if (current.length() > 0) {
            lines.add(current.toString());
        }
        return lines;
    }

    /** A janela do sistema para escolher o arquivo, fora da thread do jogo. */
    private void pick() {
        if (choosing) {
            return;
        }
        choosing = true;
        Thread worker = new Thread(() -> {
            try {
                java.awt.FileDialog dialog = new java.awt.FileDialog((java.awt.Frame) null, "Escolher imagem da capa",
                        java.awt.FileDialog.LOAD);
                dialog.setFilenameFilter((dir, name) -> name.toLowerCase(java.util.Locale.ROOT).matches(".*\\.(png|jpe?g)"));
                dialog.setVisible(true);
                String file = dialog.getFile();
                if (file == null) {
                    status = "";
                } else {
                    String added = cosmetics.files().add(new java.io.File(dialog.getDirectory(), file));
                    platform.runLater(() -> {
                        cosmetics.useImage(added);
                        status = "Imagem aplicada.";
                    });
                }
            } catch (java.io.IOException | IllegalArgumentException e) {
                status = e.getMessage() == null ? "Não foi possível usar essa imagem." : e.getMessage();
            } catch (Exception | LinkageError e) {
                status = "A janela não abriu: ponha a imagem na pasta.";
            } finally {
                choosing = false;
            }
        }, "YinClient-Arquivo");
        worker.setDaemon(true);
        worker.start();
    }

    private void drawPreview(Canvas canvas, int x, int y, int width, int height) {
        if (!dragging) {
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
        double radians = Math.toRadians(yaw);
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        float scale = Math.min(width / 3.0F, height / 2.25F);
        float cx = x + width / 2.0F;
        float cy = y + height * 0.5F - 0.45F * scale;
        Integer[] order = new Integer[quads.size()];
        float[] depth = new float[quads.size()];
        float[][] rotated = new float[quads.size()][12];
        for (int i = 0; i < order.length; i++) {
            order[i] = i;
            float[] p = quads.get(i);
            float sum = 0;
            for (int v = 0; v < 4; v++) {
                float px = p[v * 3];
                float pz = p[v * 3 + 2];
                rotated[i][v * 3] = px * cos + pz * sin;
                rotated[i][v * 3 + 1] = p[v * 3 + 1];
                rotated[i][v * 3 + 2] = -px * sin + pz * cos;
                sum += rotated[i][v * 3 + 2];
            }
            depth[i] = sum / 4;
        }
        java.util.Arrays.sort(order, (a, b) -> Float.compare(depth[b], depth[a]));
        for (int index : order) {
            fillQuad(canvas, rotated[index], colors.get(index), cx, cy, scale, x, y, width, height);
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
        Hit hit = new Hit(x, y, width, ROW - 1, action);
        canvas.fill(x, y, width, ROW - 1, active ? Theme.ACCENT : hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = MenuView.fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + 3, active ? Theme.ON_ACCENT : Theme.TEXT, false);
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
    public void click(int mouseX, int mouseY, int button) {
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
    public void drag(int mouseX, int mouseY) {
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
