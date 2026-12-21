package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.Theme;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;

import java.util.function.Predicate;

/** Lista do Tab: o símbolo do client ao lado de quem também usa o Yin Client, e ping em números. */
public class TabEditor extends Module {

    /** Largura que o número do ping precisa além das barrinhas. */
    private static final int PING_ROOM = 12;

    private final BooleanSetting icon = register(new BooleanSetting("Ícone do Yin Client", true));
    private final BooleanSetting share = register(new BooleanSetting("Mostrar meu ícone aos outros", true));
    private final ColorSetting iconColor = register(new ColorSetting("Cor do ícone", 0xFF8B7BFF));
    private final BooleanSetting pingNumbers = register(new BooleanSetting("Ping em números", false));

    /** Quem, além de você, o servidor do client confirmou que usa o Yin Client. */
    private final Predicate<String> others;

    public TabEditor(Predicate<String> others) {
        super("Tab Editor", "Mostra no Tab o ícone de quem usa o Yin Client e, se quiser, o ping em números.",
                Category.PVP);
        this.others = others;
    }

    @Override
    public boolean enabledByDefault() {
        return true;
    }

    /** Verdadeiro para anunciar este jogador aos outros usuários. */
    public boolean sharesPresence() {
        return isEnabled() && share.get();
    }

    /** Verdadeiro para marcar com o símbolo do client o jogador com esse nick. */
    public boolean showsIcon(String name) {
        return isEnabled() && icon.get()
                && (name.equalsIgnoreCase(Minecraft.getMinecraft().getSession().getUsername()) || others.test(name));
    }

    public int iconTint() {
        return iconColor.current();
    }

    /** Espaços que somam pelo menos essa largura: a do espaço muda com a fonte em uso. */
    public static String room(int width) {
        StringBuilder spaces = new StringBuilder(" ");
        while (spaces.length() < 16 && Minecraft.getMinecraft().fontRendererObj.getStringWidth(spaces.toString()) < width) {
            spaces.append(' ');
        }
        return spaces.toString();
    }

    @Override
    protected String tabSuffix(NetworkPlayerInfo info) {
        return pingNumbers.get() ? room(PING_ROOM) : "";
    }

    @Override
    protected boolean onTabPing(NetworkPlayerInfo info, String shownName, int columnWidth, int x, int y) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!pingNumbers.get()) {
            GlStateManager.color(1, 1, 1, 1);
            return false;
        }
        int ping = info.getResponseTime();
        String text = ping < 0 || ping > 9999 ? "?" : String.valueOf(ping);
        int color = ping < 0 ? Theme.TEXT_MUTED : ping < 100 ? 0xFF5CE08A : ping < 200 ? 0xFFF5C84C : 0xFFE5484D;
        GlStateManager.enableBlend();
        mc.fontRendererObj.drawStringWithShadow(text, x + columnWidth - 1 - mc.fontRendererObj.getStringWidth(text),
                y, color);
        GlStateManager.color(1, 1, 1, 1);
        return true;
    }
}
