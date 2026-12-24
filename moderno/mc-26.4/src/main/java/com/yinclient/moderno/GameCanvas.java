package com.yinclient.moderno;

import com.yinclient.moderno.core.Canvas;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public final class GameCanvas implements Canvas {

    private final GuiGraphicsExtractor graphics;
    private final Font font;

    public GameCanvas(GuiGraphicsExtractor graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        graphics.fill(x, y, x + width, y + height, argb);
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        graphics.text(font, text, x, y, argb, shadow);
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public void rich(Object text, int x, int y, int argb, boolean shadow) {
        graphics.text(font, (net.minecraft.network.chat.Component) text, x, y, argb, shadow);
    }

    @Override
    public int richWidth(Object text) {
        return font.width((net.minecraft.network.chat.Component) text);
    }

    @Override
    public void item(Object stack, int x, int y) {
        graphics.item((net.minecraft.world.item.ItemStack) stack, x, y);
    }

    @Override
    public void effect(String descriptionId, int x, int y) {
        Pictures.effect(graphics, descriptionId, x, y);
    }

    @Override
    public void picture(com.yinclient.moderno.core.Picture picture, int x, int y, int width, int height) {
        Pictures.draw(graphics, picture, x, y, width, height);
    }

    @Override
    public void gradient(int x, int y, int width, int height, int topArgb, int bottomArgb) {
        graphics.fillGradient(x, y, x + width, y + height, topArgb, bottomArgb);
    }

    @Override
    public void turn(float degrees) {
        graphics.pose().rotate((float) Math.toRadians(degrees));
    }

    @Override
    public void push(float x, float y, float scale) {
        graphics.pose().pushMatrix();
        graphics.pose().translate(x, y);
        graphics.pose().scale(scale, scale);
    }

    @Override
    public void raise() {
        graphics.pose().pushMatrix();
        graphics.nextStratum();
    }

    @Override
    public void pop() {
        graphics.pose().popMatrix();
    }

    @Override
    public void clip(int x, int y, int width, int height) {
        graphics.enableScissor(x, y, x + width, y + height);
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }
}
