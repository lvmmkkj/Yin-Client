package com.yinclient.ui.widget;

import com.yinclient.core.ClientCore;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.ui.MenuScale;
import com.yinclient.ui.menu.MenuBackground;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import java.io.IOException;

/**
 * Base das telas do client: escala própria do menu (independente do guiScale), coordenadas do mouse
 * nessa escala, arraste e cliques.
 */
public abstract class YinScreen extends GuiScreen {

    protected final Focus focus = new Focus();
    protected Canvas canvas;
    protected int pixelScale = 1;

    /** Desenha a tela, já na escala do menu. */
    protected abstract void draw(int screenWidth, int screenHeight);

    /** Verdadeiro para escurecer o mundo por trás (ou desenhar o fundo do menu fora de um mundo). */
    protected boolean dimsWorld() {
        return false;
    }

    protected final int menuX(int rawX) {
        return rawX / pixelScale;
    }

    protected final int menuY(int rawY) {
        return (mc.displayHeight - rawY - 1) / pixelScale;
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
    }

    @Override
    public final void drawScreen(int ignoredX, int ignoredY, float partialTicks) {
        // Tudo é recalculado a cada quadro, acompanhando a resolução e o guiScale.
        ClientCore.getInstance().getAppearance().applyTheme();
        int gameScale = new ScaledResolution(mc).getScaleFactor();
        pixelScale = MenuScale.of(gameScale, mc.displayHeight);
        if (focus.drag != null) {
            if (Mouse.isButtonDown(0) || Mouse.isButtonDown(1)) {
                focus.drag.accept(menuX(Mouse.getX()));
            } else {
                focus.drag = null;
            }
        }
        if (dimsWorld()) {
            if (mc.theWorld == null) {
                MenuBackground.draw(width + 1, height + 1);
            } else {
                RenderUtils.rect(0, 0, width + 1, height + 1, Theme.OVERLAY);
            }
        }
        float factor = pixelScale / (float) gameScale;
        GlStateManager.pushMatrix();
        GlStateManager.scale(factor, factor, 1.0F);
        canvas.begin(menuX(Mouse.getX()), menuY(Mouse.getY()));
        draw(mc.displayWidth / pixelScale, mc.displayHeight / pixelScale);
        GlStateManager.popMatrix();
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
}
