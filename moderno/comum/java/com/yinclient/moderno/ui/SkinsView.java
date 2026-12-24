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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Skin da conta offline: arquivos da pasta, braços, cópia de um nick original e compartilhamento. */
public final class SkinsView implements View {

    private static final int HEADER = 24;
    private static final int ROW = 22;
    private static final int LIST = 128;

    private final Platform platform;
    private final Skins skins;
    private final SkinLibrary library;
    private final String name;
    private final List<Hit> hits = new ArrayList<>();
    private String selected;
    private Picture picture;
    private int[] drawn;
    private int drawnHeight;
    private final Map<String, int[]> read = new HashMap<>();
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
        select(current.isEmpty() ? null : current);
    }

    /** A skin escolhida na lista; null é a do jogo. */
    private void select(String file) {
        selected = file;
        drop();
    }

    private void drop() {
        if (picture != null) {
            picture.release();
            picture = null;
        }
        drawn = null;
    }

    /** Os pixels de um arquivo da pasta, ou da skin do jogo com null; lidos uma vez. */
    private int[] pixels(String file) {
        String key = file == null ? "" : file;
        if (!read.containsKey(key)) {
            byte[] png = null;
            try {
                if (file == null) {
                    png = platform.localSkin();
                } else {
                    png = com.yinclient.staff.common.SkinPng.normalize(
                            Files.readAllBytes(new File(library.folder(), file).toPath()));
                    png = png == null ? null : SkinLibrary.square(png);
                }
            } catch (IOException | RuntimeException e) {
                status = "Não foi possível ler esse arquivo.";
            }
            read.put(key, png == null ? null : AccountSkin.decode(png));
        }
        return read.get(key);
    }

    /** O rosto, com a camada de cabelo por cima, em quadrados de 2. */
    private static void face(Canvas canvas, int[] skin, int x, int y) {
        for (int j = 0; j < 8; j++) {
            for (int i = 0; i < 8; i++) {
                int color = skin == null ? Theme.CONTROL_HOVER : skin[(8 + j) * 64 + 40 + i];
                if (skin != null && color >>> 24 == 0) {
                    color = skin[(8 + j) * 64 + 8 + i] | 0xFF000000;
                }
                canvas.fill(x + i * 2, y + j * 2, 2, 2, color);
            }
        }
    }

    /** O personagem de frente, um pouco de lado, desenhado uma vez por escolha. */
    private void character(Canvas canvas, int x, int y, int width, int height) {
        int[] skin = pixels(selected);
        if (skin == null || height < 24) {
            return;
        }
        float density = Math.max(1, platform.guiScale());
        int pw = Math.round(width * density);
        int ph = Math.round(height * density);
        if (picture == null || drawn != skin || drawnHeight != ph) {
            drop();
            List<float[]> quads = new ArrayList<>();
            List<Integer> colors = new ArrayList<>();
            boolean thin = selected != null && selected.equals(library.fileOf(name)) ? library.isThin(name)
                    : AccountSkin.isThin(skin);
            CosmeticsView.skinFigure(quads, colors, skin, thin, false);
            float scale = ph * 0.94F / 2.0F;
            try {
                picture = platform.picture(SoftFigure.render(quads, colors, -25, 8, pw, ph, scale, pw / 2.0F,
                        ph / 2.0F - 0.5F * scale, 2));
            } catch (IOException | RuntimeException e) {
                status = "Não foi possível desenhar a skin.";
            }
            drawn = skin;
            drawnHeight = ph;
        }
        if (picture != null) {
            canvas.picture(picture, x, y, width, height);
        }
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int panelWidth = Math.min(380, width - 16);
        int panelHeight = Math.min(250, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, 10, Theme.PANEL);
        canvas.text("SKINS", left + 10, top + 10, Theme.ACCENT, false);

        List<String> files = new ArrayList<>();
        files.add(null);
        files.addAll(library.files());
        String active = library.fileOf(name);
        visible = Math.max(1, (panelHeight - HEADER - 28) / ROW);
        offset = Math.max(0, Math.min(offset, files.size() - visible));
        for (int i = offset; i < files.size() && i < offset + visible; i++) {
            String file = files.get(i);
            int y = top + HEADER + (i - offset) * ROW;
            Hit hit = new Hit(left + 6, y, LIST - 10, ROW - 2, () -> select(file));
            boolean on = java.util.Objects.equals(file, selected);
            Shapes.rounded(canvas, hit.x, y, hit.width, hit.height, 5, on ? Theme.ACCENT_SOFT
                    : hit.contains(mouseX, mouseY) ? Theme.SURFACE_HOVER : Theme.SURFACE);
            face(canvas, pixels(file), hit.x + 3, y + 2);
            String label = file == null ? "Padrão" : file.substring(0, file.length() - 4).replace("mojang_", "");
            boolean worn = file == null ? active.isEmpty() : file.equals(active);
            canvas.text(MenuView.fit(canvas, label, hit.width - 30), hit.x + 24, y + 6,
                    worn ? Theme.ACCENT : on ? Theme.TEXT : Theme.TEXT_MUTED, false);
            hits.add(hit);
        }
        Hit.button(hits, canvas, left + 6, top + panelHeight - 22, LIST - 10, "Abrir a pasta", mouseX, mouseY,
                () -> platform.openFile(library.folder().toPath()));

        int x = left + LIST + 6;
        int inner = panelWidth - LIST - 14;
        boolean offline = platform.offlineAccount();
        canvas.text(MenuView.fit(canvas, "Conta: " + name, inner), x, top + 10, Theme.TEXT_MUTED, false);
        int buttons = top + panelHeight - 92;
        int stage = buttons - top - HEADER - 4;
        Shapes.rounded(canvas, x, top + HEADER, inner, stage, 8, Theme.SURFACE);
        int figure = Math.min(inner, stage);
        character(canvas, x + (inner - figure) / 2, top + HEADER + 4, figure, stage - 8);
        if (!offline) {
            canvas.text(MenuView.fit(canvas, "Skins só em contas offline.", inner - 8), x + 4, top + HEADER + 4,
                    Theme.TEXT_MUTED, false);
        }

        int half = (inner - 4) / 2;
        String file = selected;
        Hit.button(hits, canvas, x, buttons, half, "Usar esta skin", mouseX, mouseY, () -> {
            if (file == null) {
                reset();
            } else {
                use(file);
            }
        });
        Hit.button(hits, canvas, x + half + 4, buttons,
                half, "Braços: " + (library.isThin(name) ? "finos" : "normais"), mouseX, mouseY, this::arms);

        int fieldWidth = inner - half - 4;
        Shapes.rounded(canvas, x, buttons + 19, fieldWidth, 16, 6, typing ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = nick.isEmpty() && !typing ? "Copiar de um nick..." : nick + (typing ? "_" : "");
        canvas.text(MenuView.fit(canvas, shown, fieldWidth - 8), x + 4, buttons + 23,
                nick.isEmpty() && !typing ? Theme.TEXT_MUTED : Theme.TEXT, false);
        hits.add(new Hit(x, buttons + 19, fieldWidth, 16, () -> typing = true));
        Hit.button(hits, canvas, x + fieldWidth + 4, buttons + 19, half,
                library.isDownloading() ? "Buscando..." : "Copiar", mouseX, mouseY, this::copy);

        SkinShare share = library.share();
        if (share != null && offline) {
            Hit.button(hits, canvas, x, buttons + 38, half, "Compartilhar: " + (share.isSharing() ? "sim" : "não"),
                    mouseX, mouseY, () -> share.setSharing(!share.isSharing()));
            Hit.button(hits, canvas, x + half + 4, buttons + 38, half,
                    "Ver outros: " + (share.isViewing() ? "sim" : "não"), mouseX, mouseY,
                    () -> share.setViewing(!share.isViewing()));
        }
        String message = !status.isEmpty() ? status : library.status();
        if (message.isEmpty() && share != null && offline) {
            message = share.status();
        }
        if (message.isEmpty()) {
            message = active.isEmpty() ? "Usando a skin do jogo." : "Em uso: " + active;
        }
        canvas.text(MenuView.fit(canvas, message, inner), x, buttons + 60, Theme.TEXT_MUTED, false);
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
        read.clear();
        library.copy(text, name);
        typing = false;
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        typing = false;
        Hit.click(hits, mouseX, mouseY, button);
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset = Math.max(0, Math.min(offset - direction, library.files().size() + 1 - visible));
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
