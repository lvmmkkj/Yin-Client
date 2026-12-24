package com.yinclient.ui.account;

import com.yinclient.account.AccountList;
import com.yinclient.account.MicrosoftLogin;
import com.yinclient.account.MinecraftAccount;
import com.yinclient.account.SessionSwitcher;
import com.yinclient.render.PlayerPreview;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.skin.OfflineSkins;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.TextInput;
import com.yinclient.ui.widget.View;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.Sys;

import java.io.IOException;
import java.util.ArrayList;
import java.util.function.Consumer;

/** Conteúdo do seletor de contas. */
final class AccountsView implements View {

    private interface Operation {
        void run() throws IOException;
    }

    private final AccountList accounts;
    private final SessionSwitcher sessions;
    private final MicrosoftLogin microsoft;
    private final Consumer<String> report;
    private final Runnable changed;
    private final OfflineSkins skins;
    private final Consumer<String> dress;
    private final TextInput name = new TextInput("", 16, value -> {
    });

    /** @param dress abre a tela de skin do nome offline dado */
    AccountsView(AccountList accounts, SessionSwitcher sessions, MicrosoftLogin microsoft,
                 Consumer<String> report, Runnable changed, OfflineSkins skins, Consumer<String> dress) {
        this.skins = skins;
        this.dress = dress;
        this.changed = changed;
        this.microsoft = microsoft;
        this.accounts = accounts;
        this.sessions = sessions;
        this.report = report;
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        int offset = canvas.text("Em uso: " + sessions.currentName() + " (" + sessions.currentKind() + ")",
                x, y, width, Theme.TEXT);
        offset += canvas.text("A troca vale na próxima entrada em um mundo ou servidor.",
                x, y + offset + 2, width, Theme.TEXT_MUTED) + Theme.PADDING;

        if (skins.isOfflineSession()) {
            String label = "Mudar minha skin";
            canvas.button(x, y + offset, Math.min(width, canvas.buttonWidth(label)), label, false,
                    (mx, b) -> dress.accept(sessions.currentName()));
            offset += Theme.CONTROL_HEIGHT + Theme.PADDING;
        }

        if (!sessions.isOriginal()) {
            String label = "Voltar para " + sessions.originalName();
            int labelWidth = Math.min(width, canvas.buttonWidth(label));
            canvas.button(x, y + offset, labelWidth, label, false, (mx, b) -> switched(sessions::restore));
            offset += Theme.CONTROL_HEIGHT + Theme.PADDING;
        }

        offset += microsoft(canvas, x, y + offset, width) + Theme.PADDING;

        offset += canvas.text("OFFLINE (não entra em servidores que exigem conta original)", x, y + offset,
                width, Theme.ACCENT) + Theme.GAP;
        int addWidth = canvas.buttonWidth("Adicionar");
        canvas.textBox(x, y + offset, width - addWidth - Theme.GAP, name, name.get(), "Nome do jogador",
                (mx, b) -> canvas.focus.input = name);
        canvas.button(x + width - addWidth, y + offset, addWidth, "Adicionar", false, (mx, b) -> attempt(() -> {
            accounts.add(name.get().trim());
            name.set("");
        }));
        offset += Theme.CONTROL_HEIGHT + Theme.PADDING;

        for (String account : new ArrayList<String>(accounts.getNames())) {
            offset += row(canvas, account, sessions.isUsing(account, "offline"), x, y + offset, width,
                    () -> switched(() -> sessions.useOffline(account)), () -> attempt(() -> accounts.remove(account)),
                    skins.preview(account, AccountList.offlineId(account)).texture, () -> dress.accept(account))
                    + Theme.GAP;
        }
        return offset;
    }

    private void switched(Runnable change) {
        change.run();
        changed.run();
        report.accept("Conta em uso: " + sessions.currentName());
    }

    private int microsoft(Canvas canvas, int x, int y, int width) {
        int offset = canvas.text("MICROSOFT", x, y, width, Theme.ACCENT) + Theme.GAP;
        for (String line : canvas.wrap("Entre com a sua conta original. A senha é digitada só no site da Microsoft.",
                width)) {
            offset += canvas.text(line, x, y + offset, width, Theme.TEXT_MUTED);
        }
        offset += Theme.GAP;
        for (MinecraftAccount account : microsoft.getAccounts()) {
            offset += row(canvas, account.getName(), sessions.isUsing(account.getName(), "Microsoft"),
                    x, y + offset, width, () -> switched(() -> sessions.useMicrosoft(account)),
                    () -> microsoft.forget(account), null, null)
                    + Theme.GAP;
        }
        if (!microsoft.getStatus().isEmpty()) {
            offset += canvas.text(microsoft.getStatus(), x, y + offset, width, Theme.TEXT_MUTED) + Theme.GAP;
        }
        String code = microsoft.getUserCode();
        String toOpen = microsoft.takeUrlToOpen();
        if (toOpen != null) {
            GuiScreen.setClipboardString(microsoft.getUserCode());
            open(toOpen);
        }
        if (code != null) {
            offset += canvas.text("Código: " + code, x, y + offset, width, Theme.TEXT) + Theme.GAP;
            int copy = canvas.buttonWidth("Copiar código");
            canvas.button(x, y + offset, copy, "Copiar código", false,
                    (mx, b) -> GuiScreen.setClipboardString(code));
            int open = canvas.buttonWidth("Abrir site");
            String url = microsoft.getVerificationUrl();
            canvas.button(x + copy + Theme.GAP, y + offset, open, "Abrir site", false, (mx, b) -> open(url));
            offset += Theme.CONTROL_HEIGHT + Theme.GAP;
        }
        String label = microsoft.isRunning() ? "Cancelar login" : "Entrar com Microsoft";
        canvas.button(x, y + offset, canvas.buttonWidth(label), label, false, (mx, b) -> {
            if (microsoft.isRunning()) {
                microsoft.cancel();
            } else {
                microsoft.start();
            }
        });
        return offset + Theme.CONTROL_HEIGHT;
    }

    /** Só abre endereços HTTPS da própria Microsoft. */
    private void open(String url) {
        if (url != null && url.matches("https://([a-z0-9-]+\\.)*microsoft\\.com/.*")) {
            Sys.openURL(url);
        } else {
            report.accept("Abra o site manualmente: microsoft.com/link");
        }
    }

    /** @param face e {@code skin} só existem em contas offline */
    private int row(Canvas canvas, String account, boolean active, int x, int y, int width,
                    Runnable use, Runnable remove, ResourceLocation face, Runnable skin) {
        int height = Theme.CONTROL_HEIGHT + 2 * Theme.PADDING;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, Theme.SURFACE);
        if (active) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS, Theme.ACCENT);
        }
        int textX = x + Theme.PADDING;
        if (face != null) {
            PlayerPreview.face(face, textX, y + (height - 14) / 2, 14);
            textX += 14 + Theme.GAP + 2;
        }
        canvas.font.drawString(account, textX, y + Theme.PADDING + 3, Theme.TEXT);
        int removeWidth = canvas.buttonWidth("Remover");
        int useWidth = canvas.buttonWidth("Usar");
        int right = x + width - Theme.PADDING;
        canvas.button(right - removeWidth, y + Theme.PADDING, removeWidth, "Remover", false, Theme.DANGER,
                (mx, b) -> remove.run());
        int useX = right - removeWidth - Theme.GAP - useWidth;
        canvas.button(useX, y + Theme.PADDING, useWidth, "Usar", active, (mx, b) -> use.run());
        if (skin != null) {
            int skinWidth = canvas.buttonWidth("Skin");
            canvas.button(useX - Theme.GAP - skinWidth, y + Theme.PADDING, skinWidth, "Skin", false,
                    (mx, b) -> skin.run());
        }
        return height;
    }

    private void attempt(Operation operation) {
        try {
            operation.run();
        } catch (IllegalArgumentException e) {
            report.accept(e.getMessage());
        } catch (IOException e) {
            LogManager.getLogger("YinClient").error("Falha ao salvar a lista de contas", e);
            report.accept("Falha ao salvar a lista de contas. Veja o log.");
        }
    }
}
