package com.yinclient.ui.clickgui;

import com.yinclient.render.ModuleIcons;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import com.yinclient.module.Module;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.ui.Motion;
import com.yinclient.ui.menu.Glass;
import com.yinclient.ui.widget.Canvas;
import com.yinclient.ui.widget.View;
import org.lwjgl.input.Keyboard;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Cartões de módulo em duas colunas: nome, categoria e chave em cima; atalho e Config embaixo. */
final class ModuleGridView implements View {

    private static final int PAD = 7;
    private static final int TWO_COLUMNS = 220;

    private final Supplier<List<Module>> modules;
    private final Supplier<String> emptyMessage;
    private final Supplier<Module> selected;
    private final Consumer<Module> open;

    ModuleGridView(Supplier<List<Module>> modules, Supplier<String> emptyMessage, Supplier<Module> selected,
                   Consumer<Module> open) {
        this.modules = modules;
        this.emptyMessage = emptyMessage;
        this.selected = selected;
        this.open = open;
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        List<Module> list = modules.get();
        if (list.isEmpty()) {
            return canvas.text(emptyMessage.get(), x, y + PAD, width, Theme.TEXT_MUTED) + PAD;
        }
        int columns = width >= TWO_COLUMNS ? 2 : 1;
        int cardWidth = (width - (columns - 1) * Theme.GAP) / columns;
        int textWidth = cardWidth - 2 * PAD - ICON - Theme.GAP - Theme.SWITCH_WIDTH - Theme.GAP;
        Module current = selected.get();
        int offset = 0;
        for (int first = 0; first < list.size(); first += columns) {
            int last = Math.min(first + columns, list.size());
            // Os cartões da mesma linha têm a altura do maior, sem cortar nomes.
            int names = Canvas.LINE;
            for (int i = first; i < last; i++) {
                names = Math.max(names, canvas.wrap(list.get(i).getName(), textWidth).size() * Canvas.LINE);
            }
            int height = PAD + names + Canvas.LINE + 6 + Canvas.LINE + PAD;
            for (int i = first; i < last; i++) {
                card(canvas, list.get(i), list.get(i) == current, x + (i - first) * (cardWidth + Theme.GAP),
                        y + offset, cardWidth, height, names, textWidth);
            }
            offset += height + Theme.GAP;
        }
        return offset - Theme.GAP;
    }

    private static final int ICON = 18;

    private static void icon(String module, int x, int y, int size) {
        ResourceLocation image = new ResourceLocation("yinclient", ModuleIcons.path(module));
        Minecraft mc = Minecraft.getMinecraft();
        mc.getTextureManager().bindTexture(image);
        mc.getTextureManager().getTexture(image).setBlurMipmap(true, false);
        GlStateManager.color(1, 1, 1, 1);
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
        Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, 64, 64, size, size, 64, 64);
        GlStateManager.disableBlend();
    }

    private void card(Canvas canvas, Module module, boolean active, int x, int y, int width, int height,
                      int names, int textWidth) {
        boolean hovered = canvas.hovered(x, y, width, height);
        Glass.panel(x, y, width, height, 8, active);
        canvas.area(x, y, width, height, (mx, b) -> open.accept(module));

        RenderUtils.roundedRect(x + PAD, y + PAD, ICON, ICON, 5,
                module.isEnabled() ? Theme.ACCENT_SOFT : Theme.CONTROL);
        icon(module.getName(), x + PAD + 3, y + PAD + 3, ICON - 6);
        int textX = x + PAD + ICON + Theme.GAP;
        canvas.text(module.getName(), textX, y + PAD, textWidth, Theme.TEXT);
        canvas.font.drawString(ClickGuiScreen.shortName(module.getCategory()), textX, y + PAD + names,
                Theme.TEXT_MUTED);
        if (!module.locked()) {
            canvas.toggle(x + width - PAD - Theme.SWITCH_WIDTH, y + PAD, module, module.isEnabled(),
                    (mx, b) -> module.toggle());
        }

        int line = y + PAD + names + Canvas.LINE + 2;
        RenderUtils.rect(x + PAD, line, width - 2 * PAD, 1, Glass.BORDER);
        KeybindSetting keybind = module.getKeybind();
        String key = keybind.get() == KeybindSetting.NONE ? "Sem tecla" : "Tecla " + Keyboard.getKeyName(keybind.get());
        canvas.font.drawString(canvas.font.trimStringToWidth(key, width - 2 * PAD - 42), x + PAD, line + 5,
                Theme.TEXT_MUTED);
        String config = "Config";
        int configWidth = canvas.font.getStringWidth(config);
        canvas.font.drawString(config, x + width - PAD - configWidth, line + 5,
                Motion.mix(Theme.TEXT_MUTED, Theme.TEXT, hovered ? 1 : 0));
    }
}
