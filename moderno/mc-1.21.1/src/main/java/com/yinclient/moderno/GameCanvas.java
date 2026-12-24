package com.yinclient.moderno;

import com.yinclient.moderno.core.Canvas;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

public final class GameCanvas implements Canvas {

    private final GuiGraphics graphics;
    private final Font font;

    public GameCanvas(GuiGraphics graphics, Font font) {
        this.graphics = graphics;
        this.font = font;
    }

    private static final boolean SCALED_BY_GAME = net.fabricmc.loader.api.FabricLoader.getInstance()
            .getModContainer("minecraft").get().getMetadata().getVersion().getFriendlyString().equals("1.21.4");

    @Override
    public void fill(int x, int y, int width, int height, int argb) {
        graphics.fill(x, y, x + width, y + height, argb);
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        graphics.drawString(font, text, x, y, argb, shadow);
    }

    @Override
    public int textWidth(String text) {
        return font.width(text);
    }

    @Override
    public void rich(Object text, int x, int y, int argb, boolean shadow) {
        graphics.drawString(font, (net.minecraft.network.chat.Component) text, x, y, argb, shadow);
    }

    @Override
    public int richWidth(Object text) {
        return font.width((net.minecraft.network.chat.Component) text);
    }

    @Override
    public void item(Object stack, int x, int y) {
        graphics.renderItem((net.minecraft.world.item.ItemStack) stack, x, y);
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
        graphics.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(degrees));
    }

    @Override
    public void push(float x, float y, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
    }

    @Override
    public void raise() {
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 400);
    }

    @Override
    public void pop() {
        graphics.pose().popPose();
    }

    @Override
    public void clip(int x, int y, int width, int height) {
        // Este código também vale para a 1.21.4, em que o jogo já aplica a escala: converter lá cortava a tela.
        if (SCALED_BY_GAME) {
            graphics.enableScissor(x, y, x + width, y + height);
            return;
        }
        // Até a 1.21.1 o recorte ignora a escala do desenho: os cantos são convertidos aqui.
        org.joml.Matrix4f pose = graphics.pose().last().pose();
        org.joml.Vector3f from = pose.transformPosition(x, y, 0, new org.joml.Vector3f());
        org.joml.Vector3f to = pose.transformPosition(x + width, y + height, 0, new org.joml.Vector3f());
        graphics.enableScissor((int) Math.floor(from.x), (int) Math.floor(from.y), (int) Math.ceil(to.x),
                (int) Math.ceil(to.y));
    }

    @Override
    public void unclip() {
        graphics.disableScissor();
    }
}
