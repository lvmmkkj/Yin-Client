package com.yinclient.ui.staff;

import com.yinclient.core.ClientCore;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.staff.client.StaffService;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import com.yinclient.ui.widget.TextInput;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;

import java.io.IOException;

/** Senha de equipe digitada com máscara, sem passar pelo chat. */
public class StaffLoginScreen extends GuiScreen {

    private static final int WIDTH = 200;
    private static final int HEIGHT = 92;
    private static final int WARNING = 0xFFFF6B6B;

    private final StaffService staff = ClientCore.getInstance().getStaff();
    private final Focus focus = new Focus();
    private final TextInput password = new TextInput("", 64, value -> {
    });
    private Canvas canvas;

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        canvas = new Canvas(fontRendererObj, focus);
        focus.input = password;
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        password.set("");
        focus.clear();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        ClientCore.getInstance().getAppearance().applyTheme();
        canvas.begin(mouseX, mouseY);
        RenderUtils.rect(0, 0, width, height, Theme.OVERLAY);
        int x = (width - WIDTH) / 2;
        int y = (height - HEIGHT) / 2;
        RenderUtils.roundedRect(x, y, WIDTH, HEIGHT, Theme.PANEL_RADIUS, 0xFF000000 | Theme.PANEL);
        int inner = x + Theme.PADDING;
        int innerWidth = WIDTH - 2 * Theme.PADDING;
        fontRendererObj.drawString("Acesso da equipe", inner, y + Theme.PADDING, Theme.TEXT);
        // O endereço oficial não precisa aparecer. Outro endereço aparece sempre: é para lá que a
        // senha vai, e alguém pode ter convencido a pessoa a trocar.
        if (staff.isOfficialServer()) {
            line("Servidor oficial", inner, y + 22, innerWidth, Theme.TEXT_MUTED);
        } else if (staff.getAddress().isEmpty()) {
            line("Sem servidor configurado", inner, y + 22, innerWidth, Theme.TEXT_MUTED);
        } else {
            line("Não oficial: " + staff.getAddress(), inner, y + 21, innerWidth, WARNING);
            line("Voltar: /servidorstaff oficial", inner, y + 30, innerWidth, WARNING);
        }
        StringBuilder mask = new StringBuilder();
        for (int i = 0; i < password.get().length(); i++) {
            mask.append('*');
        }
        canvas.textBox(inner, y + 40, innerWidth, password, mask.toString(), "Senha de equipe",
                (mx, b) -> focus.input = password);
        int half = (innerWidth - Theme.GAP) / 2;
        canvas.button(inner, y + 64, half, "Entrar", true, (mx, b) -> submit());
        canvas.button(inner + half + Theme.GAP, y + 64, half, "Cancelar", false,
                (mx, b) -> mc.displayGuiScreen(null));
    }

    private void line(String text, int x, int y, int width, int color) {
        fontRendererObj.drawString(fontRendererObj.trimStringToWidth(text, width), x, y, color);
    }

    private void submit() {
        String value = password.get();
        mc.displayGuiScreen(null);
        staff.login(value);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        focus.input = password;
        canvas.click(mouseX, mouseY, button);
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            mc.displayGuiScreen(null);
        } else if (key == Keyboard.KEY_RETURN || key == Keyboard.KEY_NUMPADENTER) {
            submit();
        } else {
            password.keyTyped(character, key);
        }
    }
}
