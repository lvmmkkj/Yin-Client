package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Menus;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.core.Servers;
import com.yinclient.moderno.core.YinCore;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;

import java.util.ArrayList;
import java.util.List;

/** Servidores com ping, adicionar e remover, sobre a mesma lista do jogo. */
public final class ServersView implements View {

    private static final int ROW = 34;

    private final YinCore core;
    private final Platform platform;
    private Servers servers;
    private final List<Hit> hits = new ArrayList<>();
    private final StringBuilder name = new StringBuilder();
    private final StringBuilder address = new StringBuilder();
    /** O campo que recebe o texto, ou {@code null} fora do cadastro. */
    private StringBuilder field;
    private boolean adding;
    private int selected = -1;
    /** O segundo clique confirma a remoção. */
    private boolean removing;
    private int offset;
    private float factor = 1;

    public ServersView(YinCore core) {
        this.core = core;
        this.platform = core.platform();
    }

    @Override
    public void render(Canvas canvas, int width, int height, int rawX, int rawY) {
        if (servers == null) {
            servers = platform.servers();
        }
        servers.poll();
        int gameScale = Math.max(1, Math.round(platform.guiScale()));
        factor = MenuScale.of(gameScale, platform.windowHeight()) / (float) gameScale;
        int screenWidth = Math.round(width / factor);
        int screenHeight = Math.round(height / factor);
        int mouseX = Math.round(rawX / factor);
        int mouseY = Math.round(rawY / factor);
        hits.clear();

        canvas.push(0, 0, factor);
        MenuBackground.draw(platform, canvas, screenWidth, screenHeight, mouseX, mouseY);
        int panel = Math.min(440, screenWidth - 16);
        int tall = Math.min(300, screenHeight - 16);
        int x = (screenWidth - panel) / 2;
        int y = (screenHeight - tall) / 2;
        MenuBackground.panel(canvas, x, y, panel, tall, 12, false);
        canvas.text("Servidores", x + 12, y + 10, Theme.TEXT, false);
        int right = x + panel - 12;
        right = button(canvas, right, y + 8, "Voltar", mouseX, mouseY,
                () -> platform.open(new MainMenuView(core)));
        right = button(canvas, right - 4, y + 8, "+ Adicionar", mouseX, mouseY, () -> {
            adding = true;
            field = name;
        });
        right = button(canvas, right - 4, y + 8, "Atualizar", mouseX, mouseY, servers::refresh);
        button(canvas, right - 4, y + 8, "Clássica", mouseX, mouseY,
                () -> platform.openGame(Menus.Destination.MULTIPLAYER));
        if (adding) {
            form(canvas, x + 12, y + 34, panel - 24, mouseX, mouseY);
        } else {
            list(canvas, x + 8, y + 32, panel - 16, tall - 66, mouseX, mouseY);
            bottom(canvas, x + 12, y + tall - 26, panel - 24, mouseX, mouseY);
        }
        canvas.pop();
    }

    private void list(Canvas canvas, int x, int y, int width, int height, int mouseX, int mouseY) {
        int visible = Math.max(1, height / ROW);
        offset = Math.max(0, Math.min(offset, servers.size() - visible));
        if (servers.size() == 0) {
            canvas.text("Nenhum servidor ainda. Use + Adicionar.", x + 4, y + 8, Theme.TEXT_MUTED, false);
        }
        for (int i = offset; i < servers.size() && i < offset + visible; i++) {
            int index = i;
            int row = y + (i - offset) * ROW;
            Hit hit = new Hit(x, row, width, ROW - 2, () -> {
                // Clicar de novo no marcado entra.
                if (selected == index) {
                    servers.connect(index);
                } else {
                    selected = index;
                    removing = false;
                }
            });
            canvas.fill(x, row, width, ROW - 2,
                    selected == i ? Theme.CONTROL_HOVER : hit.contains(mouseX, mouseY) ? Theme.CONTROL : 0x30000000);
            long ping = servers.ping(i);
            String state = ping >= 0 ? ping + " ms  " + servers.players(i) : ping == -1 ? "offline" : "...";
            canvas.text(MenuView.fit(canvas, servers.name(i), width - canvas.textWidth(state) - 20), x + 8, row + 6,
                    Theme.TEXT, false);
            canvas.text(state, x + width - 8 - canvas.textWidth(state), row + 6, Theme.TEXT_MUTED, false);
            String motd = servers.motd(i).replace('\n', ' ').trim();
            canvas.text(MenuView.fit(canvas, motd.isEmpty() ? servers.address(i) : motd, width - 16), x + 8, row + 18,
                    Theme.TEXT_MUTED, false);
            hits.add(hit);
        }
    }

    private void bottom(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        if (selected < 0 || selected >= servers.size()) {
            return;
        }
        int half = (width - 4) / 2;
        Hit.button(hits, canvas, x, y, half, "Entrar", mouseX, mouseY, () -> servers.connect(selected));
        Hit.button(hits, canvas, x + half + 4, y, half, removing ? "Clique de novo para remover" : "Remover",
                mouseX, mouseY, () -> {
                    if (removing) {
                        servers.remove(selected);
                        selected = -1;
                    }
                    removing = !removing;
                });
    }

    private void form(Canvas canvas, int x, int y, int width, int mouseX, int mouseY) {
        input(canvas, x, y, width, "Nome", name);
        input(canvas, x, y + 34, width, "Endereço", address);
        int half = (width - 4) / 2;
        Hit.button(hits, canvas, x, y + 70, half, "Salvar", mouseX, mouseY, this::save);
        Hit.button(hits, canvas, x + half + 4, y + 70, half, "Cancelar", mouseX, mouseY, this::leaveForm);
    }

    private void input(Canvas canvas, int x, int y, int width, String label, StringBuilder value) {
        canvas.text(label, x, y, Theme.TEXT_MUTED, false);
        canvas.fill(x, y + 11, width, 16, Theme.CONTROL);
        String shown = field == value ? value + "_" : value.toString();
        canvas.text(MenuView.fit(canvas, shown, width - 8), x + 4, y + 15, Theme.TEXT, false);
        hits.add(new Hit(x, y + 11, width, 16, () -> field = value));
    }

    private void save() {
        if (address.toString().trim().isEmpty()) {
            field = address;
            return;
        }
        String title = name.toString().trim();
        servers.add(title.isEmpty() ? address.toString().trim() : title, address.toString().trim());
        leaveForm();
    }

    private void leaveForm() {
        adding = false;
        field = null;
        name.setLength(0);
        address.setLength(0);
    }

    private int button(Canvas canvas, int right, int y, String label, int mouseX, int mouseY, Runnable action) {
        int width = canvas.textWidth(label) + 14;
        Hit.button(hits, canvas, right - width, y, width, label, mouseX, mouseY, action);
        return right - width;
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        Hit.click(hits, Math.round(mouseX / factor), Math.round(mouseY / factor), button);
    }

    @Override
    public void scroll(int mouseX, int mouseY, int direction) {
        offset -= Integer.signum(direction);
    }

    @Override
    public boolean key(int code, Key kind) {
        if (!adding) {
            return false;
        }
        if (kind == Key.ESCAPE) {
            leaveForm();
        } else if (kind == Key.ENTER) {
            save();
        } else if (kind == Key.BACKSPACE && field != null && field.length() > 0) {
            field.setLength(field.length() - 1);
        }
        return true;
    }

    @Override
    public void typed(String text) {
        if (field != null) {
            field.append(text, 0, Math.min(text.length(), 128 - field.length()));
        }
    }

    @Override
    public void closed() {
        if (servers != null) {
            servers.close();
            servers = null;
        }
    }
}
