package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Picture;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.Skins;
import com.yinclient.render.Theme;
import com.yinclient.skin.SkinLibrary;
import com.yinclient.staff.client.SkinShare;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** Skin da conta offline: arquivos da pasta, braços, cópia de um nick original e compartilhamento. */
public final class SkinsView implements View {

    private static final int HEADER = 24;
    private static final int ROW = 16;
    private static final int LIST = 128;

    private final Platform platform;
    private final Skins skins;
    private final SkinLibrary library;
    private final String name;
    private final List<Hit> hits = new ArrayList<>();
    private String selected;
    private Picture picture;
    private String status = "";
    private String nick = "";
    private boolean typing;
    private int offset;
    private int visible = 1;

    public SkinsView(Platform platform, Skins skins) {
        this.platform = platform;
        this.skins = skins;
        this.library = skins.library();
        this.name = platform.nickname();
        String current = library.fileOf(name);
        List<String> files = library.files();
        select(current.isEmpty() ? files.isEmpty() ? null : files.get(0) : current);
    }

    private void select(String file) {
        selected = file;
        drop();
        if (file != null) {
            try {
                byte[] png = com.yinclient.staff.common.SkinPng.normalize(
                        Files.readAllBytes(new File(library.folder(), file).toPath()));
                if (png != null) {
                    picture = platform.picture(SkinLibrary.square(png));
                }
            } catch (IOException | RuntimeException e) {
                status = "Não foi possível ler esse arquivo.";
            }
        }
    }

    private void drop() {
        if (picture != null) {
            picture.release();
            picture = null;
        }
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
        canvas.text("SKINS", left + 8, top + 9, Theme.ACCENT, true);

        List<String> files = library.files();
        visible = Math.max(1, (panelHeight - HEADER - 26) / ROW);
        offset = Math.max(0, Math.min(offset, files.size() - visible));
        for (int i = offset; i < files.size() && i < offset + visible; i++) {
            String file = files.get(i);
            int y = top + HEADER + (i - offset) * ROW;
            Hit hit = new Hit(left + 4, y, LIST - 8, ROW - 2, () -> select(file));
            boolean on = file.equals(selected);
            canvas.fill(hit.x, y, hit.width, hit.height, on ? Theme.ACCENT
                    : hit.contains(mouseX, mouseY) ? Theme.SURFACE_HOVER : Theme.SURFACE);
            canvas.text(MenuView.fit(canvas, file.replace(".png", ""), hit.width - 6), hit.x + 3, y + 3,
                    on ? Theme.ON_ACCENT : Theme.TEXT, false);
            hits.add(hit);
        }
        if (files.isEmpty()) {
            canvas.text(MenuView.fit(canvas, "Pasta vazia.", LIST - 12), left + 6, top + HEADER + 3,
                    Theme.TEXT_MUTED, false);
        }
        button(canvas, left + 4, top + panelHeight - 22, LIST - 8, "Abrir a pasta", mouseX, mouseY,
                () -> platform.openFile(library.folder().toPath()));

        int x = left + LIST + 8;
        int inner = panelWidth - LIST - 16;
        boolean offline = platform.offlineAccount();
        canvas.text(MenuView.fit(canvas, "Conta: " + name, inner), x, top + 9, Theme.TEXT, false);
        if (!offline) {
            canvas.text(MenuView.fit(canvas, "Esta é uma conta original: use skins só em contas offline.", inner), x,
                    top + 22, Theme.TEXT_MUTED, false);
        }
        int buttons = top + panelHeight - 96;
        if (picture != null) {
            int room = buttons - top - 44;
            int side = Math.max(16, Math.min(inner, room));
            canvas.picture(picture, x + (inner - side) / 2, top + 28 + (room - side) / 2, side, side);
        }
        String active = library.fileOf(name);
        canvas.text(MenuView.fit(canvas, active.isEmpty() ? "Usando a skin do jogo." : "Em uso: " + active, inner), x,
                buttons - 10, Theme.TEXT_MUTED, false);

        int half = (inner - 4) / 2;
        String file = selected;
        button(canvas, x, buttons + 2, half, "Usar esta skin", mouseX, mouseY, () -> use(file));
        button(canvas, x + half + 4, buttons + 2, half, "Skin do jogo", mouseX, mouseY, this::reset);
        button(canvas, x, buttons + 20, inner,
                "Braços: " + (library.isThin(name) ? "finos (Alex)" : "normais (Steve)"), mouseX, mouseY, this::arms);

        int field = x;
        int fieldWidth = inner - half - 4;
        canvas.fill(field, buttons + 38, fieldWidth, 16, typing ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = nick.isEmpty() && !typing ? "Copiar de um nick..." : nick + (typing ? "_" : "");
        canvas.text(MenuView.fit(canvas, shown, fieldWidth - 6), field + 3, buttons + 42,
                nick.isEmpty() && !typing ? Theme.TEXT_MUTED : Theme.TEXT, false);
        hits.add(new Hit(field, buttons + 38, fieldWidth, 16, () -> typing = true));
        button(canvas, x + fieldWidth + 4, buttons + 38, half, library.isDownloading() ? "Buscando..." : "Copiar",
                mouseX, mouseY, this::copy);

        SkinShare share = library.share();
        if (share != null && offline) {
            button(canvas, x, buttons + 56, half, "Compartilhar: " + (share.isSharing() ? "sim" : "não"), mouseX,
                    mouseY, () -> share.setSharing(!share.isSharing()));
            button(canvas, x + half + 4, buttons + 56, half, "Ver outros: " + (share.isViewing() ? "sim" : "não"),
                    mouseX, mouseY, () -> share.setViewing(!share.isViewing()));
        }
        String message = !status.isEmpty() ? status : library.status();
        if (message.isEmpty() && share != null && offline) {
            message = share.status();
        }
        canvas.text(MenuView.fit(canvas, message, inner), x, buttons + 76, Theme.TEXT_MUTED, false);
    }

    private void use(String file) {
        if (file == null) {
            status = "Escolha um arquivo da lista.";
            return;
        }
        try {
            library.choose(name, file);
            status = "Skin aplicada.";
        } catch (IOException | IllegalArgumentException e) {
            status = e.getMessage() == null ? "Não foi possível usar essa skin." : e.getMessage();
        }
    }

    private void reset() {
        try {
            library.clear(name);
            status = "Voltou à skin do jogo.";
        } catch (IOException e) {
            status = "Não foi possível salvar a escolha.";
        }
    }

    private void arms() {
        try {
            if (!library.fileOf(name).isEmpty()) {
                library.setThin(name, !library.isThin(name));
            }
        } catch (IOException e) {
            status = "Não foi possível salvar a escolha.";
        }
    }

    private void copy() {
        String text = nick.trim();
        if (text.isEmpty()) {
            status = "Digite o nick da conta original.";
            return;
        }
        status = "";
        library.copy(text, name);
        typing = false;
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
        typing = false;
        for (Hit hit : hits) {
            if (button == 0 && hit.contains(mouseX, mouseY)) {
                hit.action.run();
                return;
            }
        }
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset = Math.max(0, Math.min(offset - direction, library.files().size() - visible));
    }

    @Override
    public boolean key(int code, Key kind) {
        if (!typing) {
            return false;
        }
        switch (kind) {
            case ESCAPE:
                typing = false;
                return true;
            case ENTER:
                copy();
                return true;
            case BACKSPACE:
                if (!nick.isEmpty()) {
                    nick = nick.substring(0, nick.length() - 1);
                }
                return true;
            case PASTE:
                typed(platform.clipboard());
                return true;
            default:
                return true;
        }
    }

    @Override
    public void typed(String text) {
        if (!typing || text == null) {
            return;
        }
        for (char c : text.trim().toCharArray()) {
            if (nick.length() < 16 && (Character.isLetterOrDigit(c) || c == '_')) {
                nick += c;
            }
        }
    }

    @Override
    public void closed() {
        drop();
    }
}
