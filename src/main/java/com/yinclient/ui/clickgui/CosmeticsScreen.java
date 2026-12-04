package com.yinclient.ui.clickgui;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.visual.cosmetics.Cosmetics;
import com.yinclient.profile.ProfileManager;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Scissor;
import com.yinclient.render.Theme;
import com.yinclient.ui.Appearance;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.MenuBackground;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import com.yinclient.module.hud.HidesHud;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;
import java.util.List;

/** Tela própria dos cosméticos: um palco grande para o personagem e o catálogo ao lado. */
public class CosmeticsScreen extends GuiScreen implements HidesHud {

    private static final int MARGIN = 8;
    private static final int MAX_WIDTH = 640;
    private static final int MAX_HEIGHT = 390;
    private static final int HEADER = 28;
    private static final int STAGE_PERCENT = 46;
    private static final int SCROLL_STEP = 24;

    private final ProfileManager profiles;
    /** Menu de onde a tela foi aberta. */
    private final GuiScreen back;
    /** Para onde ir ao fechar o menu inteiro; {@code null} é o jogo. */
    private final GuiScreen exit;
    private final Focus focus = new Focus();
    private final Cosmetics cosmetics;
    private final CosmeticsView catalog;
    private final PreviewCamera camera = new PreviewCamera();
    private final Appearance appearance;

    private Canvas canvas;
    private int pixelScale = 1;
    private int scroll;
    private int maxScroll;
    private int stageLeft;
    private int stageTop;
    private int stageWidth;
    private int stageHeight;
    private float turn = 20;
    private boolean spinning = true;
    private long lastFrame;

    CosmeticsScreen(ProfileManager profiles, GuiScreen back, GuiScreen exit) {
        this.profiles = profiles;
        this.back = back;
        this.exit = exit;
        this.cosmetics = ClientCore.getInstance().getCosmetics();
        this.catalog = new CosmeticsView(cosmetics, () -> {
        });
        this.catalog.onCategoryChange(() -> scroll = 0);
        this.appearance = ClientCore.getInstance().getAppearance();
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        canvas = new Canvas(fontRendererObj, focus);
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        focus.clear();
        profiles.save();
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private int menuX(int rawX) {
        return rawX / pixelScale;
    }

    private int menuY(int rawY) {
        return (mc.displayHeight - rawY - 1) / pixelScale;
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        pixelScale = MenuScale.of(new ScaledResolution(mc).getScaleFactor(), mc.displayHeight);
        int mouseX = menuX(Mouse.getX());
        int mouseY = menuY(Mouse.getY());
        if (focus.drag != null) {
            if (Mouse.isButtonDown(0) || Mouse.isButtonDown(1)) {
                focus.drag.accept(mouseX);
            } else {
                focus.drag = null;
            }
        }

        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;
        appearance.applyTheme();
        int panelWidth = Math.min(MAX_WIDTH, screenWidth - 2 * MARGIN);
        int panelHeight = Math.min(MAX_HEIGHT, screenHeight - 2 * MARGIN);
        int left = (screenWidth - panelWidth) / 2;
        int top = (screenHeight - panelHeight) / 2;

        if (mc.theWorld == null) {
            MenuBackground.draw(width + 1, height + 1);
        } else {
            RenderUtils.rect(0, 0, width + 1, height + 1, Theme.OVERLAY);
        }
        float factor = pixelScale / (float) new ScaledResolution(mc).getScaleFactor();
        GlStateManager.pushMatrix();
        GlStateManager.scale(factor, factor, 1.0F);

        canvas.begin(mouseX, mouseY);
        RenderUtils.roundedRect(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        drawHeader(left, top, panelWidth);

        int contentTop = top + HEADER;
        int contentHeight = panelHeight - HEADER - Theme.PADDING;
        stageLeft = left + Theme.PADDING;
        stageTop = contentTop;
        stageWidth = (panelWidth - 3 * Theme.PADDING) * STAGE_PERCENT / 100;
        stageHeight = contentHeight - Theme.CONTROL_HEIGHT - Theme.GAP;
        drawStage();
        drawStageControls(stageLeft, stageTop + stageHeight + Theme.GAP, stageWidth);

        int catalogLeft = stageLeft + stageWidth + Theme.PADDING;
        drawCatalog(catalogLeft, contentTop, left + panelWidth - Theme.PADDING - catalogLeft, contentHeight);

        if (appearance.showBorder()) {
            RenderUtils.roundedBorder(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.BORDER);
        }
        GlStateManager.popMatrix();
    }

    private void drawHeader(int left, int top, int panelWidth) {
        int y = top + (HEADER - Theme.CONTROL_HEIGHT) / 2;
        int backWidth = canvas.buttonWidth("< Voltar");
        canvas.button(left + Theme.PADDING, y, backWidth, "< Voltar", false, (mx, b) -> mc.displayGuiScreen(back));
        fontRendererObj.drawString("Cosméticos", left + 2 * Theme.PADDING + backWidth, y + 3, Theme.TEXT);

        int right = left + panelWidth - Theme.PADDING;
        right -= Theme.SWITCH_WIDTH;
        canvas.toggle(right, y, cosmetics, cosmetics.isEnabled(), (mx, b) -> cosmetics.toggle());
        right -= fontRendererObj.getStringWidth("Usar") + Theme.PADDING;
        fontRendererObj.drawString("Usar", right, y + 3, Theme.TEXT_MUTED);
        int clearWidth = canvas.buttonWidth("Tirar tudo");
        right -= clearWidth + Theme.PADDING;
        canvas.button(right, y, clearWidth, "Tirar tudo", false, (mx, b) -> cosmetics.removeAll());
    }

    private void drawStage() {
        RenderUtils.roundedRect(stageLeft, stageTop, stageWidth, stageHeight, Theme.RADIUS + 2, Theme.SURFACE);
        long now = System.currentTimeMillis();
        if (spinning && lastFrame != 0) {
            turn = (turn + Math.min(100, now - lastFrame) * 0.025F) % 360;
        }
        lastFrame = now;

        int size = camera.size(stageWidth, stageHeight);
        int feet = camera.feet(stageTop, stageHeight, size);
        boolean shown;
        // Com aproximação, o personagem passa das bordas: o recorte segura o desenho no palco.
        try (Scissor ignored = new Scissor(stageLeft, stageTop, stageWidth, stageHeight, pixelScale)) {
            RenderUtils.glow(stageLeft + stageWidth / 2.0F, feet, 0, stageWidth * 0.34F, Theme.ACCENT_SOFT,
                    Theme.ACCENT & 0x00FFFFFF);
            shown = cosmetics.drawModel(stageLeft + stageWidth / 2, feet, size, turn);
        }
        if (!shown) {
            List<String> lines = canvas.wrap("Entre em um mundo para ver o personagem.",
                    stageWidth - 2 * Theme.PADDING);
            int textY = stageTop + (stageHeight - lines.size() * Canvas.LINE) / 2;
            for (String line : lines) {
                fontRendererObj.drawString(line,
                        stageLeft + (stageWidth - fontRendererObj.getStringWidth(line)) / 2, textY, Theme.TEXT_MUTED);
                textY += Canvas.LINE;
            }
        } else {
            canvas.text("Arraste para girar, roda para aproximar", stageLeft + Theme.PADDING,
                    stageTop + Theme.PADDING, stageWidth - 2 * Theme.PADDING, Theme.TEXT_MUTED);
        }
        canvas.area(stageLeft, stageTop, stageWidth, stageHeight, (mx, b) -> {
            spinning = false;
            float start = turn;
            canvas.focus.drag = position -> turn = start + (position - mx) * 1.6F;
        });
    }

    private void drawStageControls(int x, int y, int rowWidth) {
        String[] labels = {"Corpo", "Cabeça", "Frente", "Costas", "Girar"};
        int each = (rowWidth - (labels.length - 1) * Theme.GAP) / labels.length;
        canvas.button(x, y, each, labels[0], !camera.isHead(), (mx, b) -> camera.focusHead(false));
        x += each + Theme.GAP;
        canvas.button(x, y, each, labels[1], camera.isHead(), (mx, b) -> camera.focusHead(true));
        x += each + Theme.GAP;
        canvas.button(x, y, each, labels[2], !spinning && turn == 0, (mx, b) -> face(0));
        x += each + Theme.GAP;
        canvas.button(x, y, each, labels[3], !spinning && turn == 180, (mx, b) -> face(180));
        x += each + Theme.GAP;
        canvas.button(x, y, each, labels[4], spinning, (mx, b) -> spinning = !spinning);
    }

    private void face(float angle) {
        spinning = false;
        turn = angle;
    }

    private void drawCatalog(int x, int y, int catalogWidth, int catalogHeight) {
        scroll = Math.max(0, Math.min(scroll, maxScroll));
        int used;
        canvas.clip(y, y + catalogHeight);
        try (Scissor ignored = new Scissor(x, y, catalogWidth, catalogHeight, pixelScale)) {
            used = catalog.draw(canvas, x, y - scroll, catalogWidth - Theme.GAP - 2);
        }
        canvas.unclip();
        maxScroll = Math.max(0, used - catalogHeight);
        if (maxScroll > 0) {
            int bar = Math.max(12, catalogHeight * catalogHeight / used);
            int barY = y + (catalogHeight - bar) * Math.min(scroll, maxScroll) / maxScroll;
            RenderUtils.roundedRect(x + catalogWidth - 3, barY, 3, bar, 1, Theme.CONTROL_HOVER);
        }
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        focus.clear();
        canvas.click(menuX(Mouse.getEventX()), menuY(Mouse.getEventY()), button);
    }

    @Override
    protected void mouseReleased(int mouseX, int mouseY, int state) {
        focus.drag = null;
    }

    @Override
    public void handleMouseInput() throws IOException {
        super.handleMouseInput();
        int wheel = Mouse.getEventDWheel();
        if (wheel == 0) {
            return;
        }
        int x = menuX(Mouse.getEventX());
        int y = menuY(Mouse.getEventY());
        if (x >= stageLeft && x < stageLeft + stageWidth && y >= stageTop && y < stageTop + stageHeight) {
            camera.zoom(Integer.signum(wheel));
        } else {
            scroll = Math.max(0, Math.min(maxScroll, scroll - Integer.signum(wheel) * SCROLL_STEP));
        }
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == appearance.menuKey() && focus.input == null) {
            if (!Keyboard.isRepeatEvent()) {
                mc.displayGuiScreen(exit);
            }
        } else if (key == Keyboard.KEY_ESCAPE) {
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
