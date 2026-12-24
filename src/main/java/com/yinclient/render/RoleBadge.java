package com.yinclient.render;

import com.yinclient.staff.common.Role;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.util.ResourceLocation;

/** Os ícones de cargo ao lado dos nicks, das imagens em {@code textures/tab}. */
public final class RoleBadge {

    /** Largura e altura ocupadas, em unidades da tela. */
    public static final int SIZE = 8;

    /** Lado das imagens, em pixels. */
    private static final int SOURCE = 32;

    private RoleBadge() {
    }

    private static String name(Role role) {
        switch (role) {
            case DONO:
                return "owner";
            case DESENVOLVEDOR:
                return "dev";
            case GERENTE:
                return "admin";
            case MODERADOR:
                return "mod";
            case AJUDANTE:
                return "helper";
            default:
                return "user";
        }
    }

    private static void icon(String name, int x, int y) {
        ResourceLocation image = new ResourceLocation("yinclient", "textures/tab/yin_tab_" + name + ".png");
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(image);
        ITextureObject texture = mc.getTextureManager().getTexture(image);
        GlStateManager.bindTexture(texture.getGlTextureId());
        texture.setBlurMipmap(true, false);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, SOURCE, SOURCE, SIZE, SIZE, SOURCE, SOURCE);
        GlStateManager.disableBlend();
    }

    /** O ícone de um cargo, em {@link #SIZE} unidades a partir de (x, y). */
    public static void draw(Role role, int x, int y) {
        icon(name(role), x, y);
    }

    /** Uma linha do Yin Chat: o caractere do cargo vira a imagem; o resto é texto do jogo. */
    public static void chatLine(net.minecraft.client.gui.FontRenderer font, String line, int x, int y) {
        int from = 0;
        for (int i = 0; i < line.length(); i++) {
            int icon = line.charAt(i) - com.yinclient.staff.client.GlobalChat.FIRST_ICON;
            if (icon >= 0 && icon < CHAT_NAMES.length) {
                x = font.drawStringWithShadow(line.substring(from, i), x, y, 0xFFFFFF) - 1;
                icon(CHAT_NAMES[icon], x, y);
                x += SIZE;
                from = i + 1;
            }
        }
        font.drawStringWithShadow(line.substring(from), x, y, 0xFFFFFF);
    }

    /** Na ordem dos caracteres de {@code GlobalChat.iconOf}. */
    private static final String[] CHAT_NAMES = {"helper", "mod", "dev", "owner", "admin", "user"};

    /** O ícone de quem usa o Yin Client. */
    public static void drawClient(int x, int y) {
        icon("user", x, y);
    }

    /** O X de quem perdeu o acesso aos cosméticos por mau uso. */
    public static void drawSuspended(int x, int y) {
        icon("banned", x, y);
    }
}
