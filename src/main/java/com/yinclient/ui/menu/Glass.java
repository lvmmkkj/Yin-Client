package com.yinclient.ui.menu;

import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

/** Peças do visual de vidro dos protótipos, usadas pelas telas cheias. */
public final class Glass {

    public static final int BORDER = 0x1CFFFFFF;

    private Glass() {
    }

    /** Superfície translúcida com a borda fina; com destaque quando ativa ou sob o cursor. */
    public static void panel(int x, int y, int width, int height, int radius, boolean active) {
        RenderUtils.roundedRect(x, y, width, height, radius, active ? 0xE0181C28 : 0xB80C0E14);
        if (active) {
            RenderUtils.roundedRect(x, y, width, height, radius, Theme.ACCENT & 0x00FFFFFF | 0x1C000000);
        }
        RenderUtils.roundedBorder(x, y, width, height, radius,
                active ? Theme.ACCENT & 0x00FFFFFF | 0x80000000 : BORDER);
    }

    /** Botão principal: cor de destaque cheia com um halo suave. */
    public static void primary(int x, int y, int width, int height, boolean hovered) {
        for (int i = 3; i >= 1; i--) {
            RenderUtils.roundedRect(x - i, y - i, width + 2 * i, height + 2 * i, 6 + i,
                    Theme.ACCENT & 0x00FFFFFF | (hovered ? 0x16 : 0x0C) << 24);
        }
        RenderUtils.roundedRect(x, y, width, height, 6, Theme.ACCENT);
    }

    /** Texto com espaço entre as letras. @return a largura desenhada. */
    public static int spaced(FontRenderer font, String text, int x, int y, int spacing, int color) {
        int at = x;
        for (int i = 0; i < text.length(); i++) {
            String letter = String.valueOf(text.charAt(i));
            font.drawString(letter, at, y, color);
            at += font.getStringWidth(letter) + spacing;
        }
        return at - x - spacing;
    }

    public static int spacedWidth(FontRenderer font, String text, int spacing) {
        return font.getStringWidth(text) + spacing * (text.length() - 1);
    }

    /** Texto ampliado centrado em {@code centerX}. */
    public static void title(FontRenderer font, String text, int centerX, int y, int spacing, float scale, int color) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(centerX, y, 0);
        GlStateManager.scale(scale, scale, 1);
        spaced(font, text, -spacedWidth(font, text, spacing) / 2, 0, spacing, color);
        GlStateManager.popMatrix();
    }
}
