package com.yinclient.module.impl.utility;

import com.yinclient.core.ClientCore;
import com.yinclient.module.Category;
import com.yinclient.module.hud.HudModule;
import com.yinclient.setting.NumberSetting;
import com.yinclient.staff.client.ChatWindows;
import com.yinclient.ui.staff.ChatPaint;
import com.yinclient.ui.staff.YinChatScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiScreen;
import org.lwjgl.input.Mouse;

/** O lugar e o tamanho de uma janela de chat; o resto é do {@link ChatWindows}. */
public class ChatWindow extends HudModule {

    private final NumberSetting rows = register(new NumberSetting("Linhas", 6, 3, 15, 1));
    private final NumberSetting boxWidth = register(new NumberSetting("Largura da janela", 200, 120, 400, 10));
    private final int number;
    private ChatWindows windows;

    ChatWindow(int number) {
        super("Janela de chat " + number, "Uma janela de chat à parte, com abas, criada pelo \"+\" do chat.",
                Category.UTILITY, 99, 10 + 14 * number);
        this.number = number;
    }

    public void attach(ChatWindows windows) {
        this.windows = windows;
    }

    @Override
    public boolean inMenu() {
        return false;
    }

    /** Verdadeiro quando há abas nesta janela. */
    public boolean chosen() {
        return windows != null && windows.used(number);
    }

    private static boolean chatOpen() {
        GuiScreen screen = Minecraft.getMinecraft().currentScreen;
        return screen instanceof GuiChat || screen instanceof YinChatScreen;
    }

    @Override
    public void draw(int screenWidth, int screenHeight) {
        if (windows != null) {
            Minecraft mc = Minecraft.getMinecraft();
            int[] pointer = null;
            if (chatOpen()) {
                pointer = new int[]{Mouse.getX() * screenWidth / mc.displayWidth,
                        screenHeight - Mouse.getY() * screenHeight / mc.displayHeight - 1,
                        (Mouse.isButtonDown(0) ? 1 : 0) | (Mouse.isButtonDown(1) ? 2 : 0)};
            }
            int[] area = {getX(screenWidth), getY(screenHeight), getWidth(), getHeight()};
            double scale = scalePercent() / 100.0;
            int[] changed = windows.pointer(number, area, scale, pointer);
            if (changed != null) {
                if (changed[2] != area[2] || changed[3] != area[3]) {
                    boxWidth.set(changed[2] / scale * boxWidth.get() / contentWidth(mc.fontRendererObj));
                    rows.set((changed[3] / scale - ChatWindows.BAR) / mc.fontRendererObj.FONT_HEIGHT);
                }
                moveTo(changed[0], changed[1], screenWidth, screenHeight);
            }
        }
        super.draw(screenWidth, screenHeight);
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        return stretched(boxWidth.get().intValue());
    }

    @Override
    protected boolean handlesWidth() {
        return true;
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return ChatWindows.BAR + rows.get().intValue() * font.FONT_HEIGHT;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        if (windows != null) {
            windows.paint(number, new ChatPaint(), contentWidth(font), rows.get().intValue(), chatOpen(),
                    isPreview(), ClientCore.getInstance().getModules().chatBackground(0x7F000000));
        }
    }
}
