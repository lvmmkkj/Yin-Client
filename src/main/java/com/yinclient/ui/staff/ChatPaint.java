package com.yinclient.ui.staff;

import com.yinclient.render.RenderUtils;
import com.yinclient.render.RoleBadge;
import com.yinclient.staff.client.ChatWindows;
import com.yinclient.staff.common.ChatText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.GlStateManager;

import java.util.List;

/** O desenho dos chats à parte no 1.8.9. */
public final class ChatPaint implements ChatWindows.Paint {

    private static FontRenderer font() {
        return Minecraft.getMinecraft().fontRendererObj;
    }

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        RenderUtils.rect(x, y, width, height, argb);
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        // drawRect desliga o blend, necessário para o texto.
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        font().drawString(text, x, y, argb);
    }

    @Override
    public void line(String text, int x, int y) {
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        RoleBadge.chatLine(font(), ChatText.legacyOnly(text), x, y);
    }

    @Override
    public int width(String text) {
        return font().getStringWidth(text);
    }

    @Override
    public List<String> wrap(String text, int width) {
        return font().listFormattedStringToWidth(ChatText.legacyOnly(text), width);
    }
}
