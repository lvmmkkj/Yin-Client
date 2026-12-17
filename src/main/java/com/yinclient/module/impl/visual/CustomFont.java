package com.yinclient.module.impl.visual;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.YinFontRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraftforge.fml.relauncher.ReflectionHelper;
import org.apache.logging.log4j.LogManager;

/** Troca a fonte do jogo pela do Yin; desligado, volta a fonte do Minecraft. */
public class CustomFont extends Module {

    private FontRenderer vanilla;
    private YinFontRenderer yin;
    private boolean failed;

    public CustomFont() {
        super("Custom Font", "Fonte mais limpa em todo o jogo. Desligue para usar a do Minecraft.", Category.VISUAL);
    }

    @Override
    public boolean enabledByDefault() {
        return true;
    }

    /** Chamado todo tick, ligado ou não, para aplicar a escolha também nos menus. */
    public void apply() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRendererObj == null || failed) {
            return;
        }
        if (isEnabled()) {
            if (mc.fontRendererObj == yin) {
                return;
            }
            if (yin == null) {
                try {
                    yin = new YinFontRenderer(mc);
                    ((IReloadableResourceManager) mc.getResourceManager()).registerReloadListener(yin);
                } catch (Throwable error) {
                    failed = true;
                    LogManager.getLogger("Yin Client").warn("Fonte do Yin indisponível, mantendo a do Minecraft", error);
                    return;
                }
            }
            vanilla = mc.fontRendererObj;
            yin.setUnicodeFlag(vanilla.getUnicodeFlag());
            yin.setBidiFlag(vanilla.getBidiFlag());
            swap(mc, yin);
        } else if (yin != null && mc.fontRendererObj == yin && vanilla != null) {
            swap(mc, vanilla);
        }
    }

    private static void swap(Minecraft mc, FontRenderer font) {
        mc.fontRendererObj = font;
        if (mc.currentScreen != null) {
            // A tela aberta guarda a própria referência; troca sem reabrir para não perder o estado dela.
            ReflectionHelper.setPrivateValue(GuiScreen.class, mc.currentScreen, font, "fontRendererObj", "field_146289_q");
        }
    }
}
