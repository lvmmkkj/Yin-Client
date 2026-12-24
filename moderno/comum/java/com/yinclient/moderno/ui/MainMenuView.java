package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Menus;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.Skins;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.SocialLinks;

import java.util.ArrayList;
import java.util.List;

/** Tela inicial do client, no desenho do 1.8.9: marca e botões ao centro. */
public final class MainMenuView implements View {

    private static final String COPYRIGHT = "Copyright Mojang AB. Do not distribute!";
    private final YinCore core;
    private final Platform platform;
    private final SocialLinks social = SocialLinks.load();
    private final List<Hit> hits = new ArrayList<>();
    private final int mods = ExternalModsView.installed().size();
    private int[] skin;
    private long skinAt;
    private float factor = 1;
    private int menuWidth;
    private int menuHeight;
    private int mouseX;
    private int mouseY;

    public MainMenuView(YinCore core) {
        this.core = core;
        this.platform = core.platform();
    }

    @Override
    public void render(Canvas canvas, int width, int height, int rawX, int rawY) {
        // Os menus do client têm escala própria, limitada pela altura da janela.
        int gameScale = Math.max(1, Math.round(platform.guiScale()));
        factor = MenuScale.of(gameScale, platform.windowHeight()) / (float) gameScale;
        menuWidth = Math.round(width / factor);
        menuHeight = Math.round(height / factor);
        mouseX = Math.round(rawX / factor);
        mouseY = Math.round(rawY / factor);
        hits.clear();

        canvas.push(0, 0, factor);
        MenuBackground.draw(platform, canvas, menuWidth, menuHeight, mouseX, mouseY);
        center(canvas);
        footer(canvas);
        String update = core.updateStatus();
        if (!update.isEmpty()) {
            canvas.text(update, (menuWidth - canvas.textWidth(update)) / 2, 4, Theme.TEXT_MUTED, false);
        }
        canvas.pop();
    }

    /** Quem está jogando, numa barra discreta embaixo dos botões, com o acesso à conta e à skin. */
    private void account(Canvas canvas, int y) {
        Skins skins = null;
        for (com.yinclient.moderno.module.YinModule module : core.modules()) {
            if (module instanceof Skins) {
                skins = (Skins) module;
            }
        }
        boolean offline = platform.offlineAccount();
        boolean changeable = skins != null;
        Skins account = skins;
        String name = platform.nickname();
        String kind = offline ? "Offline" : "Microsoft";
        String label = "Conta / Skin";
        int chip = changeable ? canvas.textWidth(label) + 12 : 0;
        int wide = 30 + canvas.textWidth(name) + 6 + canvas.textWidth(kind) + (changeable ? chip + 10 : 6);
        int x = (menuWidth - wide) / 2;
        MenuBackground.panel(canvas, x, y, wide, 20, 9, false);
        face(canvas, skins, x + 6, y + 4, 12);
        canvas.text(name, x + 24, y + 6, Theme.TEXT, false);
        canvas.text(kind, x + 30 + canvas.textWidth(name), y + 6, Theme.TEXT_MUTED, false);
        if (changeable) {
            int chipX = x + wide - chip - 4;
            Shapes.rounded(canvas, chipX, y + 3, chip, 14, 6,
                    over(chipX, y + 3, chip, 14) ? Theme.ACCENT : Theme.ACCENT_SOFT);
            canvas.text(label, chipX + 6, y + 6, Theme.TEXT, false);
            // Conta offline cai direto nas skins, como no 1.8.9; a troca de conta fica lá dentro.
            hits.add(new Hit(chipX, y + 3, chip, 14, offline ? account::open
                    : () -> platform.open(new AccountsView(platform, account,
                            () -> platform.open(new MainMenuView(core))))));
        }
    }

    /** O rosto da skin em 18 x 18, como no cartão do 1.8.9; a camada do chapéu vai por cima. */
    private void face(Canvas canvas, Skins skins, int x, int y, int size) {
        int[] pixels = skin(skins);
        if (pixels == null) {
            return;
        }
        canvas.push(x, y, size / 8F);
        for (int layer = 8; layer <= 40; layer += 32) {
            for (int row = 0; row < 8; row++) {
                for (int column = 0; column < 8; column++) {
                    int argb = pixels[(8 + row) * 64 + layer + column];
                    if (argb >>> 24 != 0) {
                        canvas.fill(column, row, 1, 1, argb);
                    }
                }
            }
        }
        canvas.pop();
    }

    /** Skin escolhida (offline), da conta (original) ou a que o jogo carregou; lê de novo a cada 3 s. */
    private int[] skin(Skins skins) {
        int[] account = AccountSkin.pixels(platform);
        if (account != null) {
            return account;
        }
        if (System.currentTimeMillis() - skinAt >= 3000) {
            skinAt = System.currentTimeMillis();
            byte[] chosen = skins != null && platform.offlineAccount()
                    ? skins.library().chosenPng(platform.nickname()) : null;
            skin = AccountSkin.decode(chosen != null ? chosen : platform.localSkin());
        }
        return skin;
    }

    private void center(Canvas canvas) {
        int centerX = menuWidth / 2;
        // Em janelas baixas o símbolo encolhe e depois some, sem empurrar os botões para fora.
        int buttons = 24 + 5 + 24 + 5 + 20 + 5 + 20 + 8 + 20;
        int emblem = Math.min(52, menuHeight - buttons - 36 - 80);
        if (emblem < 24) {
            emblem = 0;
        }
        int y = Math.max(8, (menuHeight - buttons - 36 - emblem - 10) / 2);
        if (emblem > 0) {
            MenuBackground.logo(platform, canvas, centerX, y + emblem / 2, emblem / 2);
            y += emblem + 10;
        }
        MenuBackground.wordmark(platform, canvas, centerX, y + 13, Math.min(190, menuWidth - 16),
                Math.max(1, Math.round(platform.guiScale())));
        y += 36;

        int width = Math.min(180, menuWidth - 16);
        int x = centerX - width / 2;
        button(canvas, x, y, width, 24, "SINGLEPLAYER", true,
                () -> platform.openGame(Menus.Destination.SINGLEPLAYER));
        button(canvas, x, y + 29, width, 24, "MULTIPLAYER", false,
                () -> platform.openGame(Menus.Destination.MULTIPLAYER));
        int half = (width - 5) / 2;
        int right = x + half + 5;
        int rest = width - half - 5;
        button(canvas, x, y + 58, half, 20, "Yin Mods", false, () -> platform.open(new MenuView(core)));
        button(canvas, right, y + 58, rest, 20, "Cosméticos", false, () -> core.openPause(2));
        button(canvas, x, y + 83, half, 20, "Opções...", false,
                () -> platform.openGame(Menus.Destination.OPTIONS));
        button(canvas, right, y + 83, rest, 20, "Mods (" + mods + ")", false,
                () -> platform.open(new ExternalModsView(platform, () -> platform.open(new MainMenuView(core)))));
        account(canvas, y + 111);
    }

    private boolean over(int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void button(Canvas canvas, int x, int y, int width, int height, String label, boolean primary,
                        Runnable action) {
        boolean hovered = over(x, y, width, height);
        if (primary) {
            Shapes.rounded(canvas, x, y, width, height, 6,
                    hovered ? Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, 0.16F) : Theme.ACCENT);
        } else {
            MenuBackground.panel(canvas, x, y, width, height, 6, hovered);
        }
        canvas.text(label, x + (width - canvas.textWidth(label)) / 2, y + (height - 8) / 2,
                primary ? Theme.ON_ACCENT : Theme.TEXT, false);
        hits.add(new Hit(x, y, width, height, action));
    }

    /** @return a borda esquerda do botão desenhado encostado em {@code right}. */
    private int pill(Canvas canvas, int right, int y, String label, Runnable action) {
        int width = canvas.textWidth(label) + 14;
        int x = right - width;
        MenuBackground.panel(canvas, x, y, width, 17, 5, over(x, y, width, 17));
        canvas.text(label, x + 7, y + 5, Theme.TEXT, false);
        hits.add(new Hit(x, y, width, 17, action));
        return x;
    }

    /** Versão e redes à esquerda, atalhos à direita e o aviso da Mojang. */
    private void footer(Canvas canvas) {
        String version = "Yin Client " + platform.clientVersion() + "  Minecraft " + platform.gameVersion();
        canvas.text(version, 8, menuHeight - 13, Theme.TEXT_MUTED, false);
        int x = pill(canvas, menuWidth - 8, menuHeight - 23, "Sair", () -> platform.openGame(Menus.Destination.QUIT));
        pill(canvas, x - 4, menuHeight - 23, "Idioma", () -> platform.openGame(Menus.Destination.LANGUAGE));
        int linkX = 8;
        for (SocialLinks.Link item : social.links()) {
            // O apoio por Pix é o primeiro e ganha uma moldura na cor dele; o resto é só o ícone.
            boolean support = item.name.startsWith("Apoie");
            int wide = support ? 24 + canvas.textWidth("Apoie") : 15;
            boolean hovered = over(linkX, menuHeight - 32, wide, 17);
            if (support) {
                int tint = item.color & 0x00FFFFFF;
                Shapes.rounded(canvas, linkX, menuHeight - 32, wide, 17, 7, tint | 0xB0000000);
                Shapes.rounded(canvas, linkX + 1, menuHeight - 31, wide - 2, 15, 6,
                        Shapes.mix(0xFF0C0E14, item.color, hovered ? 0.3F : 0.16F));
                canvas.text("Apoie", linkX + 19, menuHeight - 27, item.color, false);
            } else if (hovered) {
                Shapes.rounded(canvas, linkX, menuHeight - 32, wide, 17, 5, 0x30FFFFFF);
                canvas.text(item.name, linkX, menuHeight - 43, Theme.TEXT, false);
            }
            com.yinclient.moderno.core.Picture art = MenuView.picture(platform, item.icon());
            if (art != null) {
                canvas.picture(art, linkX + (support ? 5 : 2), menuHeight - 29, 11, 11);
            }
            hits.add(new Hit(linkX, menuHeight - 32, wide, 17, () -> platform.openLink(item.address.toString())));
            linkX += wide + 5;
        }
        canvas.text(COPYRIGHT, menuWidth - 8 - canvas.textWidth(COPYRIGHT), menuHeight - 36, Theme.TEXT_MUTED, false);
    }

    @Override
    public void click(int rawX, int rawY, int button) {
        if (button != 0) {
            return;
        }
        int x = Math.round(rawX / factor);
        int y = Math.round(rawY / factor);
        for (Hit hit : hits) {
            if (hit.contains(x, y)) {
                platform.click();
                hit.action.run();
                return;
            }
        }
    }

    @Override
    public boolean key(int code, Key kind) {
        // Esc não fecha a tela inicial.
        if (kind != Key.ESCAPE && platform.menuKeyDown()) {
            platform.open(new MenuView(core));
        }
        return kind == Key.ESCAPE;
    }
}
