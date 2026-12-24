package com.yinclient.moderno.mixin;

import com.yinclient.moderno.GameCanvas;
import com.yinclient.moderno.core.Canvas;
import com.yinclient.moderno.core.Hooks;
import com.yinclient.moderno.ui.Shapes;
import com.yinclient.render.Theme;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** O acesso ao menu do client na pausa: logo abaixo de "Voltar ao jogo" e em destaque, como no 1.8.9. */
@Mixin(PauseScreen.class)
public abstract class PauseMixin extends Screen {

    @Unique
    private Button yin$button;

    protected PauseMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void yin$mods(CallbackInfo info) {
        // A pausa sem menu (F3 + Esc) tem só o título: ali não entra botão.
        if (children().size() <= 2) {
            return;
        }
        Button resume = null;
        for (GuiEventListener child : children()) {
            if (child instanceof Button && (resume == null || ((Button) child).getY() < resume.getY())) {
                resume = (Button) child;
            }
        }
        int x = this.width / 2 - 100;
        int y = this.height - 30;
        int width = 200;
        if (resume != null) {
            // Os de baixo descem para abrir espaço e o conjunto sobe, para continuar centrado.
            for (GuiEventListener child : children()) {
                if (child instanceof AbstractWidget) {
                    AbstractWidget widget = (AbstractWidget) child;
                    boolean below = widget.getY() > resume.getY();
                    widget.setY(widget.getY() + (below ? 28 : 0) - 14);
                }
            }
            x = resume.getX();
            y = resume.getY() + resume.getHeight() + 4;
            width = resume.getWidth();
        }
        Button mods = addRenderableWidget(Button.builder(Component.literal("Mods do Yin Client"),
                button -> Hooks.openMenu()).bounds(x, y, width, 24).build());
        // Invisível: senão o botão do jogo aparece quadrado por trás dos cantos ao ser clicado.
        mods.setAlpha(0.0F);
        // Desenhado por cima do botão do jogo, na cor de destaque do client.
        yin$button = mods;
    }

    /** A 26.4 não deixa acrescentar desenho solto: o destaque entra no fim do desenho da tela. */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void yin$highlight(GuiGraphicsExtractor graphics, CallbackInfo info) {
        if (yin$button != null && children().contains(yin$button)) {
            yin$draw(new GameCanvas(graphics, Minecraft.getInstance().font), yin$button);
        }
    }

    private static void yin$draw(Canvas canvas, Button button) {
        int x = button.getX();
        int y = button.getY();
        int width = button.getWidth();
        int height = button.getHeight();
        boolean hover = button.isHighlighted();
        Shapes.rounded(canvas, x, y, width, height, 6, hover ? Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, 0.16F)
                : Theme.ACCENT);
        String text = button.getMessage().getString();
        canvas.text(text, x + (width - canvas.textWidth(text)) / 2, y + (height - 8) / 2, Theme.ON_ACCENT, false);
    }
}
