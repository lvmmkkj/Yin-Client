package com.yinclient.moderno;

import com.mojang.blaze3d.platform.InputConstants;
import com.yinclient.moderno.ui.View;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Tela do jogo que mostra uma {@link View} do client. */
final class GameScreen extends Screen {

    private final View view;

    GameScreen(View view) {
        super(Component.literal("Yin Client"));
        this.view = view;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        // Sem o desfoque do jogo: a própria tela escurece o fundo.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        view.render(new GameCanvas(graphics, font), width, height, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        boolean right = button == InputConstants.MOUSE_BUTTON_RIGHT;
        if (right || button == InputConstants.MOUSE_BUTTON_LEFT) {
            view.click((int) mouseX, (int) mouseY, right ? 1 : 0);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        view.drag((int) mouseX, (int) mouseY);
        return true;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        view.release();
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY != 0) {
            view.scroll((int) mouseX, (int) mouseY, scrollY > 0 ? 1 : -1);
        }
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scancode, int modifiers) {
        if (view.key(key, com.yinclient.moderno.game.Keys.kind(key, hasControlDown()))) {
            return true;
        }
        return super.keyPressed(key, scancode, modifiers);
    }

    @Override
    public boolean charTyped(char typed, int modifiers) {
        view.typed(String.valueOf(typed));
        return true;
    }

    @Override
    public void removed() {
        view.closed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
