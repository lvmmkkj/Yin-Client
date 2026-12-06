package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.Screenshots;
import com.yinclient.render.Theme;
import com.yinclient.screenshot.ShotLibrary;
import com.yinclient.screenshot.ShotUploader;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/** Capturas salvas: ver, copiar, abrir, gerar link e excluir. */
public final class ShotsView implements View {

    private static final int HEADER = 24;
    private static final int ROW = 16;
    private static final int LIST = 128;

    private final Platform platform;
    private final Screenshots shots;
    private final List<Hit> hits = new ArrayList<>();
    private List<File> files;
    private File selected;
    private Picture picture;
    private String status = "";
    private boolean confirming;
    private boolean open = true;
    private int offset;
    private int visible = 1;

    public ShotsView(Platform platform, Screenshots shots, File wanted, boolean upload) {
        this.platform = platform;
        this.shots = shots;
        files = shots.recent();
        select(wanted != null ? wanted : files.isEmpty() ? null : files.get(0));
        confirming = upload && selected != null && shots.links().get(selected.getName()) == null;
    }

    private void select(File file) {
        selected = file;
        confirming = false;
        status = "";
        drop();
        if (file != null) {
            shots.load(file, 640, loaded -> {
                // A resposta pode chegar depois de outra escolha ou da tela fechada.
                if (open && file.equals(selected)) {
                    drop();
                    picture = loaded;
                } else {
                    loaded.release();
                }
            }, this::report);
        }
    }

    private void drop() {
        if (picture != null) {
            picture.release();
            picture = null;
        }
    }

    private void report(String message) {
        status = message;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int panelWidth = Math.min(380, width - 16);
        int panelHeight = Math.min(224, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        canvas.fill(left, top, panelWidth, panelHeight, Theme.PANEL);
        canvas.fill(left, top, LIST, panelHeight, Theme.SIDEBAR);
        canvas.text("CAPTURAS", left + 8, top + 9, Theme.ACCENT, true);

        visible = Math.max(1, (panelHeight - HEADER - 26) / ROW);
        offset = Math.max(0, Math.min(offset, files.size() - visible));
        for (int i = offset; i < files.size() && i < offset + visible; i++) {
            File file = files.get(i);
            int y = top + HEADER + (i - offset) * ROW;
            Hit hit = new Hit(left + 4, y, LIST - 8, ROW - 2, () -> select(file));
            canvas.fill(hit.x, y, hit.width, hit.height, file.equals(selected) ? Theme.ACCENT
                    : hit.contains(mouseX, mouseY) ? Theme.SURFACE_HOVER : Theme.SURFACE);
            canvas.text(MenuView.fit(canvas, file.getName().replace(".png", ""), hit.width - 6), hit.x + 3, y + 3,
                    file.equals(selected) ? Theme.ON_ACCENT : Theme.TEXT, false);
            hits.add(hit);
        }
        button(canvas, left + 4, top + panelHeight - 22, LIST - 8, "Abrir a pasta", mouseX, mouseY,
                () -> platform.openFile(shots.directory().toPath()));

        int x = left + LIST + 8;
        int inner = panelWidth - LIST - 16;
        if (selected == null) {
            canvas.text(MenuView.fit(canvas, "Nenhuma captura ainda.", inner), x, top + 9, Theme.TEXT, false);
            return;
        }
        int buttons = top + panelHeight - 58;
        if (picture != null) {
            int room = buttons - top - 20;
            float shrink = Math.min(inner / (float) picture.width(), room / (float) picture.height());
            int wide = Math.max(1, Math.round(picture.width() * shrink));
            int tall = Math.max(1, Math.round(picture.height() * shrink));
            canvas.picture(picture, x + (inner - wide) / 2, top + 8 + (room - tall) / 2, wide, tall);
        } else {
            canvas.text("Carregando...", x, top + 9, Theme.TEXT_MUTED, false);
        }
        canvas.text(MenuView.fit(canvas, status, inner), x, buttons - 10, Theme.TEXT_MUTED, false);
        File file = selected;
        int third = (inner - 8) / 3;
        int half = (inner - 4) / 2;
        if (confirming) {
            canvas.text(MenuView.fit(canvas, "Enviar para " + ShotUploader.HOST + "?", inner), x, buttons + 3,
                    Theme.TEXT, false);
            canvas.text(MenuView.fit(canvas, "Quem tiver o link verá a imagem.", inner), x, buttons + 15,
                    Theme.TEXT_MUTED, false);
            button(canvas, x, buttons + 36, half, "Enviar", mouseX, mouseY, () -> {
                confirming = false;
                shots.upload(file, this::report);
            });
            button(canvas, x + half + 4, buttons + 36, half, "Cancelar", mouseX, mouseY, () -> confirming = false);
            return;
        }
        button(canvas, x, buttons + 2, third, "Copiar", mouseX, mouseY, () -> shots.copyImage(file, this::report));
        button(canvas, x + third + 4, buttons + 2, third, "Abrir", mouseX, mouseY,
                () -> platform.openFile(file.toPath()));
        button(canvas, x + 2 * (third + 4), buttons + 2, third, "Excluir", mouseX, mouseY, () -> discard(file));
        if (shots.links().get(file.getName()) != null) {
            button(canvas, x, buttons + 20, half, "Copiar link", mouseX, mouseY,
                    () -> shots.copyLink(file, this::report));
            button(canvas, x + half + 4, buttons + 20, half, "Abrir link", mouseX, mouseY, () -> shots.openLink(file));
        } else {
            button(canvas, x, buttons + 20, inner - 4, shots.isUploading(file) ? "Enviando..." : "Gerar link",
                    mouseX, mouseY, () -> confirming = !shots.isUploading(file));
        }
        canvas.text(MenuView.fit(canvas, "Excluir move para a subpasta " + ShotLibrary.TRASH + ".", inner), x,
                buttons + 42, Theme.TEXT_MUTED, false);
    }

    private void discard(File file) {
        try {
            ShotLibrary.discard(file);
            int index = Math.max(0, files.indexOf(file));
            files = shots.recent();
            select(files.isEmpty() ? null : files.get(Math.min(index, files.size() - 1)));
            status = "Movida para " + ShotLibrary.TRASH + ".";
        } catch (IOException e) {
            status = "Não foi possível mover o arquivo.";
        }
    }

    private void button(Canvas canvas, int x, int y, int width, String label, int mouseX, int mouseY,
                        Runnable action) {
        Hit hit = new Hit(x, y, width, 16, action);
        canvas.fill(x, y, width, 16, hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = MenuView.fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + 4, Theme.TEXT, false);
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
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset = Math.max(0, Math.min(offset - direction, files.size() - visible));
    }

    @Override
    public void closed() {
        open = false;
        drop();
    }
}
