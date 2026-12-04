package com.yinclient.ui.account;

import com.yinclient.core.ClientCore;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Scissor;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.MenuBackground;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/** Seletor de contas, aberto pela tela inicial. */
public class AccountsScreen extends GuiScreen {

    private static final int MAX_WIDTH = 320;
    private static final int MAX_HEIGHT = 300;
    private static final int HEADER = 28;
    private static final int FOOTER = 24;
    private static final int SCROLL_STEP = 24;

    private final GuiScreen back;
    private final Focus focus = new Focus();
    private AccountsView view;
    private Canvas canvas;
    private int pixelScale = 1;
    private int scroll;
    private int maxScroll;
    private String message = "";

    public AccountsScreen(GuiScreen back) {
        this.back = back;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        canvas = new Canvas(fontRendererObj, focus);
        if (view == null) {
            ClientCore core = ClientCore.getInstance();
            view = new AccountsView(core.getAccounts(), core.getSessions(), core.getMicrosoft(),
                    text -> message = text, core::onAccountChanged, core.getSkins(),
                    name -> mc.displayGuiScreen(new SkinScreen(this, name)));
        }
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        focus.clear();
    }

    private int menuX(int rawX) {
        return rawX / pixelScale;
    }

    private int menuY(int rawY) {
        return (mc.displayHeight - rawY - 1) / pixelScale;
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        ClientCore.getInstance().getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        pixelScale = MenuScale.of(gameScale, mc.displayHeight);
        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;
        int panelWidth = Math.min(MAX_WIDTH, screenWidth - 16);
        int panelHeight = Math.min(MAX_HEIGHT, screenHeight - 16);
        int left = (screenWidth - panelWidth) / 2;
        int top = (screenHeight - panelHeight) / 2;

        GlStateManager.pushMatrix();
        float factor = pixelScale / (float) gameScale;
        GlStateManager.scale(factor, factor, 1.0F);
        MenuBackground.draw(screenWidth, screenHeight, menuX(Mouse.getX()), menuY(Mouse.getY()));
        canvas.begin(menuX(Mouse.getX()), menuY(Mouse.getY()));
        RenderUtils.roundedRect(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, 0xF4000000 | Theme.PANEL);

        int headerY = top + (HEADER - Theme.CONTROL_HEIGHT) / 2;
        int backWidth = canvas.buttonWidth("< Voltar");
        canvas.button(left + Theme.PADDING, headerY, backWidth, "< Voltar", false,
                (mx, b) -> mc.displayGuiScreen(back));
        fontRendererObj.drawString("Contas", left + 2 * Theme.PADDING + backWidth, headerY + 3, Theme.TEXT);
        String copy = "Copiar meu UUID";
        int copyWidth = canvas.buttonWidth(copy);
        canvas.button(left + panelWidth - Theme.PADDING - copyWidth, headerY, copyWidth, copy, false, (mx, b) -> {
            if (mc.getSession().getProfile().getId() == null) {
                message = "Esta sessão não tem UUID.";
            } else {
                setClipboardString(mc.getSession().getProfile().getId().toString());
                message = "UUID copiado.";
            }
        });

        int x = left + Theme.PADDING;
        int y = top + HEADER;
        int contentWidth = panelWidth - 2 * Theme.PADDING;
        int contentHeight = panelHeight - HEADER - FOOTER;
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        int used;
        canvas.clip(y, y + contentHeight);
        try (Scissor ignored = new Scissor(x, y, contentWidth, contentHeight, pixelScale)) {
            used = view.draw(canvas, x, y - scroll, contentWidth);
        }
        canvas.unclip();
        maxScroll = Math.max(0, used - contentHeight);
        if (!message.isEmpty()) {
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(message, contentWidth), x,
                    top + panelHeight - FOOTER + 8, Theme.TEXT_MUTED);
        }
        GlStateManager.popMatrix();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        focus.clear();
        canvas.click(menuX(Mouse.getEventX()), menuY(Mouse.getEventY()), button);
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Integer.signum(Mouse.getEventDWheel());
        if (wheel != 0) {
            scroll = Math.max(0, Math.min(maxScroll, scroll - wheel * SCROLL_STEP));
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            if (focus.input != null) {
                focus.input = null;
            } else {
                mc.displayGuiScreen(back);
            }
        } else if (key == Keyboard.KEY_RETURN) {
            focus.input = null;
        } else if (focus.input != null) {
            focus.input.keyTyped(character, key);
        }
    }
}
