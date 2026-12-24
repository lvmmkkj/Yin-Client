package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Platform;
import com.yinclient.staff.client.ChatWindows;

import java.util.List;

/** O desenho dos chats à parte nas versões novas. */
public final class ChatPaint implements ChatWindows.Paint {

    private final Canvas canvas;
    private final Platform platform;

    public ChatPaint(Canvas canvas, Platform platform) {
        this.canvas = canvas;
        this.platform = platform;
    }

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        canvas.fill(x, y, width, height, argb);
    }

    @Override
    public void text(String text, int x, int y, int argb) {
        canvas.text(text, x, y, argb, false);
    }

    @Override
    public void line(String text, int x, int y) {
        canvas.rich(platform.rich(text), x, y, 0xFFFFFFFF, true);
    }

    @Override
    public int width(String text) {
        return canvas.textWidth(text);
    }

    @Override
    public List<String> wrap(String text, int width) {
        return YinChatView.wrap(canvas, text, width);
    }
}
