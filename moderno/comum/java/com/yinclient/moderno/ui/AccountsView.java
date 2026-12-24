package com.yinclient.moderno.ui;

import com.yinclient.account.AccountList;
import com.yinclient.account.MicrosoftLogin;
import com.yinclient.account.MinecraftAccount;
import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.module.Skins;
import com.yinclient.render.Theme;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Seletor de contas, como na 1.8.9: a do launcher, as originais (Microsoft) e as offline. */
public final class AccountsView implements View {

    private static final int MAX_WIDTH = 320;
    private static final int MAX_HEIGHT = 300;
    private static final int PAD = 8;
    private static final int ROW = 24;

    private final Platform platform;
    private final Skins skins;
    private final AccountList accounts;
    private final MicrosoftLogin microsoft;
    private final Runnable back;
    private final List<Hit> hits = new ArrayList<>();
    private final Map<String, int[]> faces = new HashMap<>();
    private String name = "";
    private boolean typing;
    private String message = "";
    private int scroll;
    private int maxScroll;
    private int from;
    private int to;

    public AccountsView(Platform platform, Skins skins, Runnable back) {
        this.platform = platform;
        this.skins = skins;
        this.accounts = skins.accounts();
        this.microsoft = skins.microsoft();
        this.back = back;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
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

        int backWidth = canvas.textWidth("< Voltar") + 12;
        Hit.button(hits, canvas, left + PAD, top + 6, backWidth, "< Voltar", mouseX, mouseY, back);
        canvas.text("Contas", left + 2 * PAD + backWidth, top + 10, Theme.TEXT, false);
        int copy = canvas.textWidth("Copiar meu UUID") + 12;
        Hit.button(hits, canvas, left + panelWidth - PAD - copy, top + 6, copy, "Copiar meu UUID", mouseX, mouseY,
                () -> {
                    platform.clipboard(platform.accountId());
                    message = "UUID copiado.";
                });

        int x = left + PAD;
        int inner = panelWidth - 2 * PAD;
        from = top + 28;
        to = top + panelHeight - 18;
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        canvas.clip(x, from, inner, to - from);
        int used = content(canvas, x, from - scroll, inner, mouseX, mouseY) + scroll - from;
        canvas.unclip();
        maxScroll = Math.max(0, used - (to - from));
        if (!message.isEmpty()) {
            canvas.text(MenuView.fit(canvas, message, inner), x, top + panelHeight - 13, Theme.TEXT_MUTED, false);
        }
    }

    /** @return a altura onde o conteúdo terminou */
    private int content(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        y = note(canvas, "Em uso: " + platform.nickname() + " (" + platform.accountKind() + ")", x, y, width,
                Theme.TEXT);
        y = note(canvas, "A troca vale na próxima entrada em um mundo ou servidor.", x, y, width,
                Theme.TEXT_MUTED) + PAD;
        if (platform.offlineAccount()) {
            y = wide(canvas, x, y, "Mudar minha skin", mouseX, mouseY, () -> skin(platform.nickname()));
        }
        if (!platform.launcherAccount()) {
            y = wide(canvas, x, y, "Voltar para " + platform.launcherName(), mouseX, mouseY,
                    () -> switched(platform::useLauncherAccount));
        }

        canvas.text("MICROSOFT", x, y, Theme.ACCENT, false);
        y = note(canvas, "Entre com a sua conta original. A senha é digitada só no site da Microsoft.", x, y + 13,
                width, Theme.TEXT_MUTED) + 3;
        for (MinecraftAccount account : microsoft.getAccounts()) {
            y = row(canvas, account.getName(), "Microsoft", x, y, width, mouseX, mouseY,
                    () -> switched(() -> platform.useMicrosoft(account)), () -> microsoft.forget(account), false);
        }
        if (!microsoft.getStatus().isEmpty()) {
            y = note(canvas, microsoft.getStatus(), x, y, width, Theme.TEXT_MUTED) + 3;
        }
        String code = microsoft.getUserCode();
        String toOpen = microsoft.takeUrlToOpen();
        if (toOpen != null) {
            platform.clipboard(microsoft.getUserCode());
            open(toOpen);
        }
        if (code != null) {
            y = note(canvas, "Código: " + code, x, y, width, Theme.TEXT) + 3;
            String url = microsoft.getVerificationUrl();
            int copy = canvas.textWidth("Copiar código") + 12;
            button(canvas, x, y, copy, "Copiar código", Theme.CONTROL, Theme.TEXT, mouseX, mouseY,
                    () -> platform.clipboard(code));
            button(canvas, x + copy + 4, y, canvas.textWidth("Abrir site") + 12, "Abrir site", Theme.CONTROL,
                    Theme.TEXT, mouseX, mouseY, () -> open(url));
            y += 20;
        }
        String login = microsoft.isRunning() ? "Cancelar login" : "Entrar com Microsoft";
        button(canvas, x, y, canvas.textWidth(login) + 12, login, Theme.CONTROL, Theme.TEXT, mouseX, mouseY, () -> {
            if (microsoft.isRunning()) {
                microsoft.cancel();
            } else {
                microsoft.start();
            }
        });
        y += 16 + PAD;

        y = note(canvas, "OFFLINE (não entra em servidores que exigem conta original)", x, y, width,
                Theme.ACCENT) + 1;
        int add = canvas.textWidth("Adicionar") + 12;
        Shapes.rounded(canvas, x, y, width - add - 4, 16, 6, typing ? Theme.CONTROL_HOVER : Theme.CONTROL);
        String shown = name.isEmpty() && !typing ? "Nome do jogador" : name + (typing ? "_" : "");
        canvas.text(shown, x + 4, y + 4, name.isEmpty() && !typing ? Theme.TEXT_MUTED : Theme.TEXT, false);
        if (visible(y)) {
            hits.add(new Hit(x, y, width - add - 4, 16, () -> typing = true));
        }
        button(canvas, x + width - add, y, add, "Adicionar", Theme.CONTROL, Theme.TEXT, mouseX, mouseY, this::add);
        y += 16 + PAD;

        for (String account : new ArrayList<>(accounts.getNames())) {
            y = row(canvas, account, "offline", x, y, width, mouseX, mouseY,
                    () -> switched(() -> platform.useOffline(account)), () -> remove(account), true);
        }
        return y;
    }

    private int row(Canvas canvas, String account, String kind, int x, int y, int width, int mouseX, int mouseY,
                    Runnable use, Runnable remove, boolean offline) {
        boolean active = kind.equals(platform.accountKind()) && account.equals(platform.nickname());
        if (active) {
            Shapes.rounded(canvas, x, y, width, ROW, 8, Theme.ACCENT);
            Shapes.rounded(canvas, x + 1, y + 1, width - 2, ROW - 2, 7, Theme.SURFACE);
        } else {
            Shapes.rounded(canvas, x, y, width, ROW, 8, Theme.SURFACE);
        }
        int textX = x + PAD;
        int[] face = offline ? face(account) : null;
        if (face != null) {
            canvas.push(textX, y + 5, 14 / 8F);
            for (int i = 0; i < 64; i++) {
                int color = face[(8 + i / 8) * 64 + 40 + i % 8];
                canvas.fill(i % 8, i / 8, 1, 1, color >>> 24 != 0 ? color
                        : face[(8 + i / 8) * 64 + 8 + i % 8] | 0xFF000000);
            }
            canvas.pop();
            textX += 20;
        }
        canvas.text(account, textX, y + 8, Theme.TEXT, false);
        int removeWidth = canvas.textWidth("Remover") + 12;
        int useWidth = canvas.textWidth("Usar") + 12;
        int right = x + width - 4;
        button(canvas, right - removeWidth, y + 4, removeWidth, "Remover", Theme.CONTROL, Theme.DANGER, mouseX,
                mouseY, remove);
        int useX = right - removeWidth - 4 - useWidth;
        button(canvas, useX, y + 4, useWidth, "Usar", active ? Theme.ACCENT : Theme.CONTROL,
                active ? Theme.ON_ACCENT : Theme.TEXT, mouseX, mouseY, use);
        if (offline) {
            int skinWidth = canvas.textWidth("Skin") + 12;
            button(canvas, useX - 4 - skinWidth, y + 4, skinWidth, "Skin", Theme.CONTROL, Theme.TEXT, mouseX,
                    mouseY, () -> skin(account));
        }
        return y + ROW + 4;
    }

    /** A skin escolhida para o nome, lida uma vez; sem ela a linha fica sem rosto. */
    private int[] face(String account) {
        if (!faces.containsKey(account)) {
            faces.put(account, AccountSkin.decode(skins.library().chosenPng(account)));
        }
        return faces.get(account);
    }

    private int wide(Canvas canvas, int x, int y, String label, int mouseX, int mouseY, Runnable action) {
        button(canvas, x, y, canvas.textWidth(label) + 12, label, Theme.CONTROL, Theme.TEXT, mouseX, mouseY, action);
        return y + 16 + PAD;
    }

    private boolean visible(int y) {
        return y >= from && y + 16 <= to;
    }

    /** Fora da área visível o botão não recebe clique. */
    private void button(Canvas canvas, int x, int y, int width, String label, int fill, int color, int mouseX,
                        int mouseY, Runnable action) {
        Hit hit = new Hit(x, y, width, 16, action);
        boolean reachable = visible(y);
        Shapes.rounded(canvas, x, y, width, 16, 6,
                fill == Theme.CONTROL && reachable && hit.contains(mouseX, mouseY) ? Theme.CONTROL_HOVER : fill);
        canvas.text(label, x + (width - canvas.textWidth(label)) / 2, y + 4, color, false);
        if (reachable) {
            hits.add(hit);
        }
    }

    private static int note(Canvas canvas, String text, int x, int y, int width, int color) {
        for (String line : MenuView.wrap(canvas, text, width)) {
            canvas.text(line, x, y, color, false);
            y += 10;
        }
        return y + 2;
    }

    private void skin(String account) {
        platform.open(new SkinsView(platform, skins, account));
    }

    private void switched(Runnable change) {
        try {
            change.run();
            skins.accountChanged();
            message = "Conta em uso: " + platform.nickname();
        } catch (RuntimeException e) {
            org.apache.logging.log4j.LogManager.getLogger("YinClient")
                    .warn("Falha ao trocar de conta: " + e.getClass().getSimpleName());
            message = "Não foi possível trocar de conta. Veja o log.";
        }
    }

    private void add() {
        try {
            accounts.add(name.trim());
            name = "";
            typing = false;
        } catch (IllegalArgumentException e) {
            message = e.getMessage();
        } catch (IOException e) {
            message = "Falha ao salvar a lista de contas.";
        }
    }

    private void remove(String account) {
        try {
            accounts.remove(account);
        } catch (IOException e) {
            message = "Falha ao salvar a lista de contas.";
        }
    }

    /** Só abre endereços HTTPS da própria Microsoft. */
    private void open(String url) {
        if (url != null && url.matches("https://([a-z0-9-]+\\.)*microsoft\\.com/.*")) {
            platform.openLink(url);
        } else {
            message = "Abra o site manualmente: microsoft.com/link";
        }
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        typing = false;
        Hit.click(hits, mouseX, mouseY, button);
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        scroll = Math.max(0, Math.min(maxScroll, scroll - direction * 20));
    }

    @Override
    public boolean key(int code, Key kind) {
        if (kind == Key.ESCAPE) {
            if (typing) {
                typing = false;
            } else {
                back.run();
            }
            return true;
        }
        if (!typing) {
            return false;
        }
        if (kind == Key.ENTER) {
            add();
        } else if (kind == Key.BACKSPACE && !name.isEmpty()) {
            name = name.substring(0, name.length() - 1);
        } else if (kind == Key.PASTE) {
            typed(platform.clipboard());
        }
        return true;
    }

    @Override
    public void typed(String text) {
        if (!typing || text == null) {
            return;
        }
        for (char c : text.trim().toCharArray()) {
            if (name.length() < 16 && (Character.isLetterOrDigit(c) || c == '_')) {
                name += c;
            }
        }
    }
}
