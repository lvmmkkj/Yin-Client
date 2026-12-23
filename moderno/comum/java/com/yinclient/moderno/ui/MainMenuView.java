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
    private Hit accountHit;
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
        account(canvas);
        topActions(canvas);
        center(canvas);
        footer(canvas);
        canvas.pop();
    }

    /** Quem está jogando, no canto superior esquerdo; contas offline trocam a skin daqui. */
    private void account(Canvas canvas) {
        Skins skins = null;
        for (com.yinclient.moderno.module.YinModule module : core.modules()) {
            if (module instanceof Skins) {
                skins = (Skins) module;
            }
        }
        boolean changeable = skins != null && platform.offlineAccount();
        String name = platform.nickname();
        String hint = changeable ? "Trocar a skin" : "Conta";
        java.util.UUID id = new java.util.UUID(0, 0);
        com.yinclient.moderno.module.YinModule badge = null;
        for (com.yinclient.moderno.module.YinModule module : core.modules()) {
            if (module.isEnabled() && module.hasTabIcon(name, id)) {
                badge = module;
            }
        }
        int mark = badge == null ? 0 : 12;
        int card = 40 + Math.max(68, Math.max(canvas.textWidth(name) + mark, canvas.textWidth(hint)));
        MenuBackground.panel(canvas, 8, 8, card, 30, 8, changeable && over(8, 8, card, 30));
        face(canvas, skins, 14, 14);
        if (badge != null) {
            badge.tabIcon(canvas, name, id, 37, 14);
        }
        canvas.text(name, 37 + mark, 14, Theme.TEXT, false);
        canvas.text(hint, 37, 24, Theme.TEXT_MUTED, false);
        accountHit = changeable ? new Hit(8, 8, card, 30, skins::open) : null;
    }

    /** O rosto da skin em 18 x 18, como no cartão do 1.8.9; a camada do chapéu vai por cima. */
    private void face(Canvas canvas, Skins skins, int x, int y) {
        int[] pixels = skin(skins);
        if (pixels == null) {
            return;
        }
        canvas.push(x, y, 18 / 8F);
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

    private void topActions(Canvas canvas) {
        for (com.yinclient.moderno.module.YinModule module : core.modules()) {
            if (module instanceof com.yinclient.module.impl.visual.cosmetics.YinCosmetics) {
                com.yinclient.module.impl.visual.cosmetics.YinCosmetics shown =
                        (com.yinclient.module.impl.visual.cosmetics.YinCosmetics) module;
                pill(canvas, menuWidth - 8, 8, "Cosméticos", () -> platform.open(new CosmeticsView(platform, shown)));
            }
        }
    }

    private void center(Canvas canvas) {
        int centerX = menuWidth / 2;
        // Em janelas baixas o símbolo encolhe e depois some, sem empurrar os botões para fora.
        int buttons = 24 + 5 + 24 + 5 + 20;
        int emblem = Math.min(52, menuHeight - buttons - 36 - 80);
        if (emblem < 24) {
            emblem = 0;
        }
        int y = Math.max(40, (menuHeight - buttons - 36 - emblem - 10) / 2);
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
                () -> platform.open(new ServersView(core)));
        int half = (width - 5) / 2;
        button(canvas, x, y + 58, half, 20, "Yin Mods", false, () -> platform.open(new MenuView(core)));
        button(canvas, x + half + 5, y + 58, width - half - 5, 20, "Opções", false,
                () -> platform.openGame(Menus.Destination.OPTIONS));
    }

    private boolean over(int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    private void button(Canvas canvas, int x, int y, int width, int height, String label, boolean primary,
                        Runnable action) {
        boolean hovered = over(x, y, width, height);
        if (primary) {
            Shapes.rounded(canvas, x - 2, y - 2, width + 4, height + 4, 8,
                    Theme.ACCENT & 0x00FFFFFF | (hovered ? 0x40 : 0x1C) << 24);
            Shapes.rounded(canvas, x, y, width, height, 6, Theme.ACCENT);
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
            // O apoio por Pix é o primeiro e ganha uma moldura na cor dele.
            boolean support = item.name.startsWith("Apoie");
            int wide = canvas.textWidth(item.name) + (support ? 14 : 0);
            boolean hovered = over(linkX, menuHeight - 31, wide, 15);
            if (support) {
                int tint = item.color & 0x00FFFFFF;
                Shapes.rounded(canvas, linkX, menuHeight - 31, wide, 15, 7, tint | 0xB0000000);
                Shapes.rounded(canvas, linkX + 1, menuHeight - 30, wide - 2, 13, 6,
                        Shapes.mix(0xFF0C0E14, item.color, hovered ? 0.3F : 0.16F));
            }
            canvas.text(item.name, linkX + (support ? 7 : 0), menuHeight - 27,
                    support ? item.color : hovered ? Theme.TEXT : Theme.TEXT_MUTED, false);
            hits.add(new Hit(linkX, menuHeight - 31, wide, 15, () -> platform.openLink(item.address.toString())));
            linkX += wide + 8;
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
        if (accountHit != null && accountHit.contains(x, y)) {
            platform.click();
            accountHit.action.run();
            return;
        }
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
