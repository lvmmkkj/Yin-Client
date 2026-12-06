package com.yinclient.moderno;

import com.mojang.blaze3d.platform.InputConstants;
import com.yinclient.moderno.ui.View;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Tela do jogo que mostra uma {@link View} do client. */
final class GameScreen extends Screen {

    private final View view;

    GameScreen(View view) {
        super(Component.literal("Yin Client"));
        this.view = view;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        // Sem o desfoque do jogo: a própria tela escurece o fundo.
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        view.render(new GameCanvas(graphics, font), width, height, mouseX, mouseY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (right || event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            view.click((int) event.x(), (int) event.y(), right ? 1 : 0);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        view.drag((int) event.x(), (int) event.y());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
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
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (view.key(event.key(), com.yinclient.moderno.game.Keys.kind(event.key(), event.hasControlDown()))) {
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        view.typed(event.codepointAsString());
        return true;
    }

    @Override
    protected void init() {
        minecraft.onTextInputFocusChange(this, true);
    }

    @Override
    public void removed() {
        minecraft.onTextInputFocusChange(this, false);
        view.closed();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
