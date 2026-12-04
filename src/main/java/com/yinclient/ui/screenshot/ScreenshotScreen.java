package com.yinclient.ui.screenshot;

import com.yinclient.core.ClientCore;
import com.yinclient.module.impl.utility.ScreenshotUploader;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.screenshot.ShotLibrary;
import com.yinclient.screenshot.ShotTexture;
import com.yinclient.screenshot.ShotUploader;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.MenuBackground;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.Focus;
import com.yinclient.module.hud.HidesHud;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.File;
import java.io.IOException;
import java.util.List;

/** Capturas recentes: prévia grande, cópia, abertura, link público e exclusão. */
public class ScreenshotScreen extends GuiScreen implements HidesHud {

    private enum Step {
        NONE, UPLOAD, DELETE
    }

    private static final int MARGIN = 8;
    private static final int WIDTH = 430;
    private static final int HEIGHT = 250;
    private static final int SIDE = 124;
    private static final int LIMIT = 200;
    private static final int PREVIEW_PIXELS = 640;

    private final ScreenshotUploader shots;
    private final Focus focus = new Focus();
    private File initial;
    private Step step;
    private List<File> files;
    private int index;
    private Canvas canvas;
    private ShotTexture texture;
    /** Muda a cada imagem pedida, para descartar respostas atrasadas. */
    private int request;
    private boolean closed;
    private String status = "";
    private int pixelScale = 1;

    public ScreenshotScreen(ScreenshotUploader shots, File initial, boolean askUpload) {
        this.shots = shots;
        this.initial = initial;
        this.step = askUpload ? Step.UPLOAD : Step.NONE;
    }

    @Override
    public void initGui() {
        canvas = new Canvas(fontRendererObj, focus);
        closed = false;
        if (files == null) {
            reload();
        }
    }

    private void reload() {
        files = ShotLibrary.recent(shots.directory(), LIMIT);
        if (initial != null) {
            boolean found = false;
            for (int i = 0; i < files.size(); i++) {
                if (files.get(i).getName().equals(initial.getName())) {
                    index = i;
                    found = true;
                }
            }
            // A confirmação de envio só vale para a captura pedida, e apenas sem link pronto.
            if (!found || shots.links().get(initial.getName()) != null) {
                step = Step.NONE;
            }
            initial = null;
        }
        index = Math.max(0, Math.min(index, files.size() - 1));
        loadPreview();
    }

    private File current() {
        return files.isEmpty() ? null : files.get(index);
    }

    private void loadPreview() {
        releasePreview();
        int wanted = ++request;
        File file = current();
        if (file != null) {
            shots.load(file, PREVIEW_PIXELS, loaded -> {
                if (closed || wanted != request) {
                    loaded.release();
                } else {
                    texture = loaded;
                }
            }, message -> status = message);
        }
    }

    private void releasePreview() {
        if (texture != null) {
            texture.release();
            texture = null;
        }
    }

    @Override
    public void onGuiClosed() {
        closed = true;
        releasePreview();
        files = null;
    }

    @Override
    public boolean doesGuiPauseGame() {
        return false;
    }

    private void move(int direction) {
        if (files.size() > 1) {
            index = Math.floorMod(index + direction, files.size());
            step = Step.NONE;
            status = "";
            loadPreview();
        }
    }

    @Override
    public void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        ClientCore.getInstance().getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        pixelScale = MenuScale.of(gameScale, mc.displayHeight);
        int screenWidth = mc.displayWidth / pixelScale;
        int screenHeight = mc.displayHeight / pixelScale;
        int panelWidth = Math.min(WIDTH, screenWidth - 2 * MARGIN);
        int panelHeight = Math.min(HEIGHT, screenHeight - 2 * MARGIN);
        int left = (screenWidth - panelWidth) / 2;
        int top = (screenHeight - panelHeight) / 2;

        if (mc.theWorld == null) {
            MenuBackground.draw(width + 1, height + 1);
        } else {
            RenderUtils.rect(0, 0, width + 1, height + 1, Theme.OVERLAY);
        }
        float factor = pixelScale / (float) gameScale;
        GlStateManager.pushMatrix();
        GlStateManager.scale(factor, factor, 1.0F);
        canvas.begin(Mouse.getX() / pixelScale, (mc.displayHeight - Mouse.getY() - 1) / pixelScale);
        RenderUtils.roundedRect(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.PANEL);
        RenderUtils.roundedBorder(left, top, panelWidth, panelHeight, Theme.PANEL_RADIUS, Theme.BORDER);

        fontRendererObj.drawString("Capturas de tela", left + 10, top + 10, Theme.TEXT);
        int close = canvas.buttonWidth("Fechar");
        canvas.button(left + panelWidth - close - 8, top + 7, close, "Fechar", false,
                (mx, b) -> mc.displayGuiScreen(null));

        int side = Math.min(SIDE, panelWidth * 36 / 100);
        int imageX = left + 8;
        int imageY = top + 28;
        int imageWidth = panelWidth - side - 24;
        int imageHeight = panelHeight - 28 - 30;
        RenderUtils.roundedRect(imageX, imageY, imageWidth, imageHeight, 6, Theme.SURFACE);
        File file = current();
        if (file == null) {
            centered("Nenhuma captura ainda. Aperte F2 no jogo.", imageX, imageY + imageHeight / 2 - 4, imageWidth);
        } else {
            if (texture != null) {
                texture.draw(imageX + 4, imageY + 4, imageWidth - 8, imageHeight - 8);
            } else {
                centered("Carregando...", imageX, imageY + imageHeight / 2 - 4, imageWidth);
            }
            drawNavigation(file, imageX, top + panelHeight - 22, imageWidth);
            drawActions(file, imageX + imageWidth + 8, imageY, side, imageHeight + 22);
        }
        GlStateManager.popMatrix();
    }

    private void centered(String text, int x, int y, int width) {
        for (String line : canvas.wrap(text, width - 8)) {
            fontRendererObj.drawString(line, x + (width - fontRendererObj.getStringWidth(line)) / 2, y,
                    Theme.TEXT_MUTED);
            y += Canvas.LINE;
        }
    }

    private void drawNavigation(File file, int x, int y, int width) {
        int arrow = canvas.buttonWidth("<");
        canvas.button(x, y, arrow, "<", false, (mx, b) -> move(-1));
        canvas.button(x + width - arrow, y, arrow, ">", false, (mx, b) -> move(1));
        String label = (index + 1) + " de " + files.size() + "  " + file.getName();
        label = fontRendererObj.trimStringToWidth(label, width - 2 * arrow - 12);
        fontRendererObj.drawString(label, x + (width - fontRendererObj.getStringWidth(label)) / 2, y + 3,
                Theme.TEXT_MUTED);
    }

    private void drawActions(File file, int x, int y, int width, int height) {
        int row = Theme.CONTROL_HEIGHT + 2 + Theme.GAP;
        int line = y;
        if (step == Step.UPLOAD) {
            line += canvas.text("A imagem vai para o " + ShotUploader.HOST + ". Quem tiver o link consegue ver, e "
                    + "um envio sem conta não pode ser apagado. Confira se não há nada pessoal nela.", x, line, width,
                    Theme.TEXT) + Theme.PADDING;
            action(x, line, width, "Enviar e copiar link", true, () -> {
                step = Step.NONE;
                shots.upload(file, message -> status = message);
            });
            action(x, line + row, width, "Cancelar", false, () -> step = Step.NONE);
            line += 2 * row;
        } else if (step == Step.DELETE) {
            line += canvas.text("Mover esta captura para a subpasta \"" + ShotLibrary.TRASH + "\"?", x, line, width,
                    Theme.TEXT) + Theme.PADDING;
            action(x, line, width, "Excluir", true, () -> delete(file));
            action(x, line + row, width, "Cancelar", false, () -> step = Step.NONE);
            line += 2 * row;
        } else {
            action(x, line, width, "Copiar imagem", true, () -> shots.copyImage(file, message -> status = message));
            line += row;
            action(x, line, width, "Abrir imagem", false, () -> shots.open(file, message -> status = message));
            line += row;
            action(x, line, width, "Abrir pasta", false,
                    () -> shots.open(shots.directory(), message -> status = message));
            line += row + Theme.GAP;
            if (shots.links().get(file.getName()) != null) {
                action(x, line, width, "Copiar link", false,
                        () -> shots.copyLink(file, message -> status = message));
                line += row;
                action(x, line, width, "Abrir link", false,
                        () -> shots.openLink(file, message -> status = message));
            } else if (shots.isUploading(file)) {
                canvas.disabledButton(x, line, width, "Enviando...");
            } else {
                action(x, line, width, "Gerar link", false, () -> {
                    step = Step.UPLOAD;
                    status = "";
                });
            }
            line += row + Theme.GAP;
            canvas.button(x, line, width, "Excluir", false, Theme.DANGER, (mx, b) -> step = Step.DELETE);
            line += row;
        }
        List<String> lines = canvas.wrap(status, width);
        int statusY = Math.max(line + Theme.GAP, y + height - lines.size() * Canvas.LINE);
        if (!status.isEmpty()) {
            canvas.text(status, x, statusY, width, Theme.ACCENT);
        }
    }

    private void action(int x, int y, int width, String label, boolean primary, Runnable run) {
        canvas.button(x, y, width, label, primary, (mx, b) -> run.run());
    }

    private void delete(File file) {
        step = Step.NONE;
        try {
            ShotLibrary.discard(file);
            status = "Movida para \"" + ShotLibrary.TRASH + "\".";
        } catch (IOException e) {
            LogManager.getLogger("YinClient").warn("Não foi possível excluir a captura", e);
            status = "Não foi possível excluir. Veja o log.";
        }
        reload();
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) throws IOException {
        canvas.click(Mouse.getEventX() / pixelScale, (mc.displayHeight - Mouse.getEventY() - 1) / pixelScale,
                button);
    }

    @Override
    protected void keyTyped(char character, int key) throws IOException {
        if (key == Keyboard.KEY_ESCAPE) {
            if (step != Step.NONE) {
                step = Step.NONE;
            } else {
                mc.displayGuiScreen(null);
            }
        } else if (key == Keyboard.KEY_LEFT) {
            move(-1);
        } else if (key == Keyboard.KEY_RIGHT) {
            move(1);
        } else if (isKeyComboCtrlC(key) && current() != null) {
            shots.copyImage(current(), message -> status = message);
        }
    }
}
