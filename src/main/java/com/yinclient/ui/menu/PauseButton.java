package com.yinclient.ui.menu;

import com.yinclient.core.ClientCore;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.ui.Motion;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.GlStateManager;

/** Os botões do client na pausa; o do Yin Mods vai na cor de destaque. */
public final class PauseButton extends GuiButton {

    public static final int HEIGHT = 20;

    private final boolean primary;

    public PauseButton(int id, int x, int y, int width, String label, boolean primary) {
        super(id, x, y, width, HEIGHT, label);
        this.primary = primary;
    }

    @Override
    public void drawButton(Minecraft mc, int mouseX, int mouseY) {
        if (!visible) {
            return;
        }
        ClientCore.getInstance().getAppearance().applyTheme();
        hovered = mouseX >= xPosition && mouseY >= yPosition && mouseX < xPosition + width
                && mouseY < yPosition + height;
        int fill = primary ? Motion.mix(Theme.ACCENT, 0xFFFFFFFF, 0.16F * Motion.progress(this, hovered))
                : hovered ? Theme.CONTROL_HOVER : Theme.CONTROL;
        RenderUtils.roundedRect(xPosition, yPosition, width, height, Theme.RADIUS, fill);
        mc.fontRendererObj.drawString(displayString,
                xPosition + (width - mc.fontRendererObj.getStringWidth(displayString)) / 2,
                yPosition + (height - 8) / 2, primary ? Theme.ON_ACCENT : Theme.TEXT);
        GlStateManager.color(1, 1, 1, 1);
    }
}
