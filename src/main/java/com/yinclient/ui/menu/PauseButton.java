package com.yinclient.ui.menu;

import com.yinclient.core.ClientCore;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.render.YinMark;
import com.yinclient.ui.Motion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

/** O acesso ao menu do client na pausa: na cor de destaque, para não se confundir com os do jogo. */
public final class PauseButton extends GuiButton {

    public static final int HEIGHT = 24;

    public PauseButton(int id, int x, int y, int width) {
        super(id, x, y, width, HEIGHT, "Mods do Yin Client");
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) {
            return;
        }
        ClientCore.getInstance().getAppearance().applyTheme();
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width
                && mouseY < yPosition + height;
        float lit = Motion.progress(this, hovered);
        int fill = Motion.mix(Theme.ACCENT, 0xFFFFFFFF, 0.16F * lit);
        RenderUtils.roundedRect(xPosition, yPosition, width, height, 6, fill);
        // O símbolo em branco e escuro, para aparecer sobre a cor de destaque.
        GlStateManager.pushMatrix();
        GlStateManager.translate(xPosition + 8, yPosition + height / 2.0F - 7, 0);
        GlStateManager.scale(1.75F, 1.75F, 1);
        YinMark.draw(0, 0, 0xFFFFFFFF, 0xFF171A28);
        GlStateManager.popMatrix();
        String text = displayString;
        mc.fontRendererObj.drawString(text, xPosition + (width - mc.fontRendererObj.getStringWidth(text)) / 2,
                yPosition + (height - 8) / 2, Theme.ON_ACCENT);
        mc.fontRendererObj.drawString(">", xPosition + width - 14 + Math.round(3 * lit), yPosition + (height - 8) / 2,
                Theme.ON_ACCENT);
        GlStateManager.color(1, 1, 1, 1);
    }
}
