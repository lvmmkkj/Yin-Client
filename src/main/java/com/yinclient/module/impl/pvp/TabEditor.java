package com.yinclient.module.impl.pvp;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.Theme;
import com.yinclient.render.YinMark;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;

import java.util.function.Predicate;

/** Lista do Tab: o símbolo do client ao lado de quem também usa o Yin Client, e ping em números. */
public class TabEditor extends Module {

    private static final String ICON_ROOM = "   ";
    private static final String PING_ROOM = "   ";

    private final BooleanSetting icon = register(new BooleanSetting("Ícone do Yin Client", true));
    private final BooleanSetting share = register(new BooleanSetting("Mostrar meu ícone aos outros", true));
    private final ColorSetting iconColor = register(new ColorSetting("Cor do ícone", 0xFF8B7BFF));
    private final BooleanSetting pingNumbers = register(new BooleanSetting("Ping em números", false));

    /** Quem, além de você, o servidor do client confirmou que usa o Yin Client. */
    private final Predicate<String> others;
    private Predicate<NetworkPlayerInfo> badged = info -> false;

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

    /** Quem já tem o ícone de um cargo não recebe também o do client. */
    public void hideIconFor(Predicate<NetworkPlayerInfo> badged) {
        this.badged = badged;
    }

    /** Verdadeiro para marcar com o símbolo do client o jogador com esse nick. */
    public boolean showsIcon(String name) {
        return isEnabled() && icon.get()
                && (name.equalsIgnoreCase(Minecraft.getMinecraft().getSession().getUsername()) || others.test(name));
    }

    public int iconTint() {
        return iconColor.current();
    }

    private boolean marks(NetworkPlayerInfo info) {
        return !badged.test(info) && showsIcon(info.getGameProfile().getName());
    }

    @Override
    protected String tabSuffix(NetworkPlayerInfo info) {
        return (marks(info) ? ICON_ROOM : "") + (pingNumbers.get() ? PING_ROOM : "");
    }

    @Override
    protected boolean onTabPing(NetworkPlayerInfo info, String shownName, int columnWidth, int x, int y) {
        Minecraft mc = Minecraft.getMinecraft();
        if (marks(info) && mc.getNetHandler() != null) {
            // O jogo desenha o rosto antes do nome nesses dois casos.
            boolean faces = mc.isIntegratedServerRunning()
                    || mc.getNetHandler().getNetworkManager().getIsencrypted();
            String name = shownName.substring(0, Math.max(0, shownName.length() - tabSuffix(info).length()));
            int markX = x + (faces ? 9 : 0) + mc.fontRendererObj.getStringWidth(name) + 2;
            YinMark.draw(markX, y, 0xFFF2F3F7, iconColor.current());
            GlStateManager.enableBlend();
        }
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
