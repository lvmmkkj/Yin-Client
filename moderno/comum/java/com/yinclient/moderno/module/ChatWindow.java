package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.core.Platform;
import com.yinclient.moderno.ui.ChatPaint;
import com.yinclient.module.Category;
import com.yinclient.setting.NumberSetting;
import com.yinclient.staff.client.ChatWindows;

/** O lugar e o tamanho de uma janela de chat; o resto é do {@link ChatWindows}. */
final class ChatWindow extends Hud {

    private final NumberSetting rows = register(new NumberSetting("Linhas", 6, 3, 15, 1));
    private final NumberSetting boxWidth = register(new NumberSetting("Largura da janela", 200, 120, 400, 10));
    private final int number;
    private final Platform platform;
    private ChatWindows windows;

    ChatWindow(int number, Platform platform) {
        super("Janela de chat " + number, Category.UTILITY, 99, 10 + 14 * number);
        this.number = number;
        this.platform = platform;
    }

    void attach(ChatWindows windows) {
        this.windows = windows;
    }

    /** Aparece só no editor de HUD; liga quando há abas nesta janela. */
    @Override
    public boolean hidden() {
        return true;
    }

    boolean chosen() {
        return windows.used(number);
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        return boxWidth.get().intValue();
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return ChatWindows.BAR + rows.get().intValue() * Canvas.FONT_HEIGHT;
    }

    @Override
    protected void beforeDraw(Canvas canvas, int screenWidth, int screenHeight) {
        int[] area = {x(canvas, screenWidth), y(canvas, screenHeight), width(canvas), height(canvas)};
        int[] changed = windows.pointer(number, area, scale(), platform.chatPointer());
        if (changed != null) {
            if (changed[2] != area[2] || changed[3] != area[3]) {
                boxWidth.set(changed[2] / scale());
                rows.set((changed[3] / scale() - ChatWindows.BAR) / Canvas.FONT_HEIGHT);
            }
            moveTo(canvas, changed[0], changed[1], screenWidth, screenHeight);
        }
    }

    @Override
    protected void drawContent(Canvas canvas) {
        windows.paint(number, new ChatPaint(canvas, platform), contentWidth(canvas), rows.get().intValue(),
                platform.chatPointer() != null, editing(), Hooks.chatBackground(0x7F000000));
    }
}
