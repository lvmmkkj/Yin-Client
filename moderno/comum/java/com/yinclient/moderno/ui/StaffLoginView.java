package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.render.Theme;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** Senha da equipe digitada com máscara, sem passar pelo chat. */
public final class StaffLoginView implements View {

    private static final int WIDTH = 200;
    private static final int LIMIT = 128;

    private final Platform platform;
    private final Consumer<String> login;
    private final List<Hit> hits = new ArrayList<>();
    private final StringBuilder password = new StringBuilder();

    public StaffLoginView(Platform platform, Consumer<String> login) {
        this.platform = platform;
        this.login = login;
    }

    @Override
    public void render(Canvas canvas, int width, int height, int mouseX, int mouseY) {
        hits.clear();
        int x = (width - WIDTH) / 2;
        int y = height / 2 - 36;
        MenuBackground.panel(canvas, x, y, WIDTH, 72, 8, false);
        canvas.text("Senha da equipe", x + 10, y + 10, Theme.TEXT, false);
        Shapes.rounded(canvas, x + 10, y + 24, WIDTH - 20, 16, 6, Theme.CONTROL);
        StringBuilder mask = new StringBuilder();
        for (int i = 0; i < Math.min(password.length(), 28); i++) {
            mask.append('*');
        }
        canvas.text(mask.append('_').toString(), x + 14, y + 28, Theme.TEXT, false);
        int half = (WIDTH - 24) / 2;
        Hit.button(hits, canvas, x + 10, y + 48, half, "Entrar", mouseX, mouseY, this::send);
        Hit.button(hits, canvas, x + 14 + half, y + 48, half, "Cancelar", mouseX, mouseY,
                () -> platform.open(null));
    }

    private void send() {
        if (password.length() > 0) {
            login.accept(password.toString());
            platform.open(null);
        }
    }

    @Override
    public void click(int mouseX, int mouseY, int button) {
        Hit.click(hits, mouseX, mouseY, button);
    }

    @Override
    public boolean key(int code, Key kind) {
        if (kind == Key.ENTER) {
            send();
            return true;
        }
        if (kind == Key.BACKSPACE && password.length() > 0) {
            password.setLength(password.length() - 1);
            return true;
        }
        return false;
    }

    @Override
    public void typed(String text) {
        password.append(text, 0, Math.min(text.length(), LIMIT - password.length()));
    }

    @Override
    public void closed() {
        password.setLength(0);
    }
}
