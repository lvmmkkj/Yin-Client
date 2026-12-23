package com.yinclient.ui.account;

import com.yinclient.account.AccountList;
import com.yinclient.core.ClientCore;
import com.yinclient.render.PlayerPreview;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Scissor;
import com.yinclient.render.Theme;
import com.yinclient.skin.OfflineSkins;
import com.yinclient.ui.widget.YinScreen;
import com.yinclient.ui.menu.MenuBackground;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/** A skin de uma conta offline: o personagem de um lado e as opções do outro. */
public class SkinScreen extends YinScreen {

    private static final int MAX_WIDTH = 460;
    private static final int MAX_HEIGHT = 300;
    private static final int HEADER = 28;
    private static final int STAGE_PERCENT = 36;
    private static final int SCROLL_STEP = 24;

    private final GuiScreen back;
    private final String name;
    private SkinView view;
    private int scroll;
    private int maxScroll;
    private String message = "";
    private float turn = 20;
    private boolean spinning = true;
    private long lastFrame;

    public SkinScreen(GuiScreen back, String name) {
        this.back = back;
        this.name = name;
    }

    @Override
    public void initGui() {
        super.initGui();
        if (view == null) {
            view = new SkinView(ClientCore.getInstance().getSkins(), name, text -> message = text);
        }
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    @Override
    protected void draw(int screenWidth, int screenHeight) {
        int mouseY = menuY(Mouse.getY());
        int panelWidth = Math.min(MAX_WIDTH, screenWidth - 16);
        int panelHeight = Math.min(MAX_HEIGHT, screenHeight - 16);
        int left = (screenWidth - panelWidth) / 2;
        int top = (screenHeight - panelHeight) / 2;

        MenuBackground.draw(screenWidth, screenHeight);
        RenderUtils.roundedRect(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, 0xF4000000 | Theme.PANEL);

        int headerY = top + (HEADER - Theme.CONTROL_HEIGHT) / 2;
        int backWidth = canvas.buttonWidth("< Voltar");
        canvas.button(left + Theme.PADDING, headerY, backWidth, "< Voltar", false,
                (mx, b) -> mc.displayGuiScreen(back));
        fontRendererObj.drawString("Skin de " + name, left + 2 * Theme.PADDING + backWidth, headerY + 3,
                Theme.TEXT);

        int contentTop = top + HEADER;
        int contentHeight = panelHeight - HEADER - Theme.PADDING;
        int stageLeft = left + Theme.PADDING;
        int stageWidth = (panelWidth - 3 * Theme.PADDING) * STAGE_PERCENT / 100;
        drawStage(stageLeft, contentTop, stageWidth, contentHeight);

        int x = stageLeft + stageWidth + Theme.PADDING;
        int width = left + panelWidth - Theme.PADDING - x;
        // A mensagem fica presa embaixo, fora da área que rola.
        int footer = message.isEmpty() ? 0 : 14;
        int height = contentHeight - footer;
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        int used;
        canvas.clip(contentTop, contentTop + height);
        try (Scissor ignored = new Scissor(x, contentTop, width, height, pixelScale)) {
            used = view.draw(canvas, x, contentTop - scroll, width - Theme.GAP - 2);
        }
        canvas.unclip();
        maxScroll = Math.max(0, used - height);
        if (maxScroll > 0) {
            int bar = Math.max(12, height * height / used);
            int barY = contentTop + (height - bar) * Math.min(scroll, maxScroll) / maxScroll;
            RenderUtils.roundedRect(x + width - 3, barY, 3, bar, 1, Theme.CONTROL_HOVER);
        }
        if (footer > 0) {
            fontRendererObj.drawString(fontRendererObj.trimStringToWidth(message, width), x,
                    contentTop + height + 4, Theme.TEXT_MUTED);
        }
    }

    private void drawStage(int x, int y, int width, int height) {
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS + 2, Theme.SURFACE);
        long now = System.currentTimeMillis();
        if (spinning && lastFrame != 0) {
            turn = (turn + Math.min(100, now - lastFrame) * 0.025F) % 360;
        }
        lastFrame = now;
        int size = Math.max(12, Math.min(Math.round((height - 24) / 2.2F), Math.round(width / 1.3F)));
        OfflineSkins.Look look = ClientCore.getInstance().getSkins().preview(name, AccountList.offlineId(name));
        try (Scissor ignored = new Scissor(x, y, width, height, pixelScale)) {
            RenderUtils.glow(x + width / 2.0F, y + height / 2.0F + size, 0, width * 0.4F, Theme.ACCENT_SOFT,
                    Theme.ACCENT & 0x00FFFFFF);
            PlayerPreview.draw(look.texture, look.thin, x + width / 2, y + height / 2 + size, size, turn, null);
        }
        canvas.area(x, y, width, height, (mx, b) -> {
            spinning = false;
            float start = turn;
            canvas.focus.drag = position -> turn = start + (position - mx) * 1.6F;
        });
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
            if (focus.input != null) {
                view.submit();
                focus.input = null;
            }
        } else if (focus.input != null) {
            focus.input.keyTyped(character, key);
        }
    }
}
