package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.FilePicker;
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

    private static final int MAX_WIDTH = 460;
    private static final int MAX_HEIGHT = 300;
    private static final int PAD = 8;
    private static final int CARD = 38;

    private final Platform platform;
    private final Skins module;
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
    private int listMax;
    private int listX;
    private int scroll;
    private int maxScroll;
    private boolean choosing;
    private volatile String picked;

    public SkinsView(Platform platform, Skins skins) {
        this(platform, skins, platform.nickname());
    }

    /** @param name a conta cuja skin é editada */
    SkinsView(Platform platform, Skins skins, String name) {
        this.module = skins;
        this.platform = platform;
        this.skins = skins;
        this.library = skins.library();
        this.name = name;
        String current = library.fileOf(name);
        select(current.isEmpty() ? null : current);
    }

    /** A conta em uso é offline, ou a tela edita a skin de outra conta da lista. */
    private boolean editable() {
        return platform.offlineAccount() || !name.equalsIgnoreCase(platform.nickname());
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
                    com.yinclient.moderno.core.Hooks.rawSkin = true;
                    try {
                        png = platform.localSkin();
                    } finally {
                        com.yinclient.moderno.core.Hooks.rawSkin = false;
                    }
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
        takePicked();
        hits.clear();
        int panelWidth = Math.min(MAX_WIDTH, width - 16);
        int panelHeight = Math.min(MAX_HEIGHT, height - 16);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        if (!platform.inWorld()) {
            MenuBackground.draw(platform, canvas, width, height, mouseX, mouseY);
        }
        canvas.fill(0, 0, width, height, Theme.OVERLAY);
        Shapes.rounded(canvas, left, top, panelWidth, panelHeight, 10, Theme.PANEL);

        // Esquerda: voltar, a biblioteca (que rola) e os botões da pasta, como na 1.8.9.
        int column = Math.max(116, panelWidth * 34 / 100);
        int x = left + PAD;
        String goBack = platform.inWorld() ? "< Voltar" : "< Voltar ao Menu Principal";
        Hit.button(hits, canvas, x, top + PAD, Math.min(column, canvas.textWidth(goBack) + 12), goBack, mouseX,
                mouseY, () -> platform.open(null));
        canvas.text("Minhas Skins", x, top + PAD + 22, Theme.TEXT, false);
        int listTop = top + PAD + 36;
        int buttonsTop = top + panelHeight - PAD - 35;
        listX = x + column + PAD / 2;
        library(canvas, x, listTop, column, Math.max(1, buttonsTop - 4 - listTop), mouseX, mouseY);
        Hit.button(hits, canvas, x, buttonsTop, column, "Abrir pasta", mouseX, mouseY,
                () -> platform.openFile(library.folder().toPath()));
        Hit.button(hits, canvas, x, buttonsTop + 19, column, choosing ? "Escolhendo..." : "Adicionar PNG...",
                mouseX, mouseY, this::pickImage);
        canvas.fill(listX, top + PAD, 1, panelHeight - 2 * PAD, Theme.CONTROL);

        // Direita: a conta, o personagem e as opções (que rolam).
        int right = x + column + PAD;
        int inner = left + panelWidth - PAD - right;
        boolean offline = editable();
        int change = canvas.textWidth("Trocar conta") + 12;
        canvas.text(MenuView.fit(canvas, "Conta ativa: " + platform.nickname(), inner - change - 4), right,
                top + PAD + 4, Theme.TEXT_MUTED, false);
        Hit.button(hits, canvas, right + inner - change, top + PAD, change, "Trocar conta", mouseX, mouseY,
                () -> platform.open(new AccountsView(platform, module,
                        () -> platform.open(new SkinsView(platform, module)))));
        int stageTop = top + PAD + 20;
        int stage = (panelHeight - PAD - 20) / 2;
        Shapes.rounded(canvas, right, stageTop, inner, stage, 8, Theme.SURFACE);
        int figure = Math.min(inner, stage);
        character(canvas, right + (inner - figure) / 2, stageTop + 4, figure, stage - 8);

        int contentTop = stageTop + stage + 4;
        int view = Math.max(1, top + panelHeight - PAD - contentTop);
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        canvas.clip(right, contentTop, inner, view);
        int used = options(canvas, right, contentTop - scroll, inner - 5, offline, contentTop,
                contentTop + view, mouseX, mouseY);
        canvas.unclip();
        maxScroll = Math.max(0, used - view);
        if (maxScroll > 0) {
            int bar = Math.max(12, view * view / used);
            canvas.fill(right + inner - 2, contentTop + (view - bar) * Math.min(scroll, maxScroll) / maxScroll,
                    2, bar, Theme.CONTROL_HOVER);
        }
    }

    /** A grade: a skin padrão e um cartão por arquivo da pasta. */
    private void library(Canvas canvas, int x, int y, int width, int height, int mouseX, int mouseY) {
        List<String> files = new ArrayList<>();
        files.add(null);
        files.addAll(library.files());
        int columns = Math.max(1, (width + 4) / 60);
        int card = (width - (columns - 1) * 4) / columns;
        String active = library.fileOf(name);
        int rows = (files.size() + columns - 1) / columns;
        listMax = Math.max(0, rows * (CARD + 4) - 4 - height);
        offset = Math.max(0, Math.min(offset, listMax));
        canvas.clip(x, y, width, height);
        for (int i = 0; i < files.size(); i++) {
            String file = files.get(i);
            int cardX = x + i % columns * (card + 4);
            int cardY = y + i / columns * (CARD + 4) - offset;
            if (cardY + CARD <= y || cardY >= y + height) {
                continue;
            }
            Hit hit = new Hit(cardX, Math.max(y, cardY), card, Math.min(y + height, cardY + CARD)
                    - Math.max(y, cardY), () -> {
                        select(file);
                        if (!editable()) {
                            status = "Skins só em contas offline.";
                        } else if (file == null) {
                            reset();
                        } else {
                            use(file);
                        }
                    });
            boolean on = file == null ? active.isEmpty() : file.equals(active);
            Shapes.rounded(canvas, cardX, cardY, card, CARD, 5, on ? Theme.ACCENT_SOFT
                    : hit.contains(mouseX, mouseY) ? Theme.SURFACE_HOVER : Theme.SURFACE);
            face(canvas, pixels(file), cardX + (card - 16) / 2, cardY + 5);
            String label = MenuView.fit(canvas,
                    file == null ? "Padrão" : file.substring(0, file.length() - 4).replace("mojang_", ""), card - 4);
            canvas.text(label, cardX + (card - canvas.textWidth(label)) / 2, cardY + 26,
                    on ? Theme.TEXT : Theme.TEXT_MUTED, false);
            hits.add(hit);
        }
        canvas.unclip();
    }

    /** Debaixo do personagem: braços, skin do jogo, cópia por nick e compartilhamento. Devolve a altura. */
    private int options(Canvas canvas, int x, int y, int width, boolean offline, int from, int to, int mouseX,
                        int mouseY) {
        if (!offline) {
            return note(canvas, "Skins só em contas offline.", x, y, width, Theme.TEXT_MUTED) - y;
        }
        int at = y;
        int half = (width - 4) / 2;
        if (!library.fileOf(name).isEmpty()) {
            boolean thin = library.isThin(name);
            button(canvas, x, at, half, "Steve (Largo)", !thin, from, to, mouseX, mouseY, () -> arms(false));
            button(canvas, x + half + 4, at, width - half - 4, "Alex (Fino)", thin, from, to, mouseX, mouseY,
                    () -> arms(true));
            at += 19;
            button(canvas, x, at, width, "Voltar à skin padrão", false, from, to, mouseX, mouseY, () -> {
                select(null);
                reset();
            });
            at += 19;
        }
        int copy = 52;
        Shapes.rounded(canvas, x, at, width - copy - 4, 16, 6, typing ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = nick.isEmpty() && !typing ? "Copiar de um nick original" : nick + (typing ? "_" : "");
        canvas.text(MenuView.fit(canvas, shown, width - copy - 12), x + 4, at + 4,
                nick.isEmpty() && !typing ? Theme.TEXT_MUTED : Theme.TEXT, false);
        if (at >= from && at + 16 <= to) {
            hits.add(new Hit(x, at, width - copy - 4, 16, () -> typing = true));
        }
        button(canvas, x + width - copy, at, copy, library.isDownloading() ? "..." : "Copiar", false, from, to,
                mouseX, mouseY, this::copy);
        at += 19;
        String message = !status.isEmpty() ? status : library.status();
        if (!message.isEmpty()) {
            at = note(canvas, message, x, at, width, Theme.TEXT);
        }
        SkinShare share = library.share();
        if (share == null) {
            return at - y;
        }
        canvas.text(MenuView.fit(canvas, "ENTRE USUÁRIOS DO CLIENT", width), x, at + 6, Theme.ACCENT, false);
        at += 20;
        at = toggle(canvas, x, at, width, "Compartilhar minha skin", share.isSharing(), from, to, mouseX, mouseY,
                () -> share.setSharing(!share.isSharing()));
        if (!share.status().isEmpty()) {
            at = note(canvas, share.status(), x, at, width, Theme.TEXT);
        }
        at = toggle(canvas, x, at, width, "Ver skins dos outros", share.isViewing(), from, to, mouseX, mouseY,
                () -> share.setViewing(!share.isViewing()));
        at = note(canvas, "Vale em servidores offline, só entre quem usa o client. Ao mostrar a sua, o servidor"
                + " do client guarda o seu nick e a imagem, e o nick fica preso a este computador. Ao ver as dos"
                + " outros, os nicks da partida são consultados nele. No chat: /skinocultar nick e"
                + " /skindenunciar nick.", x, at, width, Theme.TEXT_MUTED);
        return at - y;
    }

    private static int note(Canvas canvas, String text, int x, int y, int width, int color) {
        for (String line : MenuView.wrap(canvas, text, width)) {
            canvas.text(line, x, y, color, false);
            y += 10;
        }
        return y + 3;
    }

    private int toggle(Canvas canvas, int x, int y, int width, String label, boolean on, int from, int to,
                       int mouseX, int mouseY, Runnable action) {
        canvas.text(MenuView.fit(canvas, label, width - 36), x, y + 4, Theme.TEXT, false);
        button(canvas, x + width - 32, y, 32, on ? "ON" : "OFF", on, from, to, mouseX, mouseY, action);
        return y + 19;
    }

    /** Botão que pode estar marcado; fora da área visível não recebe clique. */
    private void button(Canvas canvas, int x, int y, int width, String label, boolean on, int from, int to,
                        int mouseX, int mouseY, Runnable action) {
        Hit hit = new Hit(x, y, width, 16, action);
        boolean reachable = y >= from && y + 16 <= to;
        Shapes.rounded(canvas, x, y, width, 16, 6, on ? Theme.ACCENT
                : reachable && hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = MenuView.fit(canvas, label, width - 4);
        canvas.text(shown, x + (width - canvas.textWidth(shown)) / 2, y + 4, on ? Theme.ON_ACCENT : Theme.TEXT,
                false);
        if (reachable) {
            hits.add(hit);
        }
    }

    /** A janela de arquivos do sistema, fora da thread do jogo para ele não travar. */
    private void pickImage() {
        if (choosing) {
            return;
        }
        choosing = true;
        status = "Escolha a skin na janela que abriu.";
        FilePicker.png("Escolha a skin", path -> picked = path);
    }

    /** O resultado da janela, aplicado na thread do jogo; "" é cancelado e "?" é falha. */
    private void takePicked() {
        String path = picked;
        if (path == null) {
            return;
        }
        picked = null;
        choosing = false;
        status = "";
        if (path.equals("?")) {
            status = "A janela não abriu. Use \"Abrir pasta\".";
        } else if (!path.isEmpty()) {
            try {
                String added = library.add(new File(path));
                read.clear();
                if (editable()) {
                    select(added);
                    use(added);
                }
            } catch (IOException | IllegalArgumentException e) {
                status = e.getMessage() == null ? "Falha ao guardar a skin." : e.getMessage();
            }
        }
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

    private void arms(boolean thin) {
        try {
            if (!library.fileOf(name).isEmpty()) {
                library.setThin(name, thin);
                drop();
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
        if (mouseX < listX) {
            offset = Math.max(0, Math.min(listMax, offset - direction * 20));
        } else {
            scroll = Math.max(0, Math.min(maxScroll, scroll - direction * 20));
        }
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
