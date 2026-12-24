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
import net.minecraft.network.chat.contents.TranslatableContents;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.ArrayList;
import java.util.List;

/** O acesso ao menu do client na pausa: logo abaixo de "Voltar ao jogo" e em destaque, como no 1.8.9. */
@Mixin(PauseScreen.class)
public abstract class PauseMixin extends Screen {

    @Unique
    private final java.util.List<Button> yin$buttons = new java.util.ArrayList<>();

    protected PauseMixin(Component title) {
        super(title);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void yin$mods(CallbackInfo info) {
        // A pausa sem menu (F3 + Esc) tem só o título: ali não entra botão.
        if (children().size() <= 2) {
            return;
        }
        yin$dropFeedback();
        Button resume = null;
        for (GuiEventListener child : children()) {
            if (child instanceof Button && (resume == null || ((Button) child).getY() < resume.getY())) {
                resume = (Button) child;
            }
        }
        int x = this.width / 2 - 100;
        int y = this.height - 54;
        int width = 200;
        if (resume != null) {
            // Como no protótipo: as duas linhas do client ficam logo acima de "Desconectar", o último botão.
            int last = resume.getY();
            for (GuiEventListener child : children()) {
                if (child instanceof Button) {
                    last = Math.max(last, ((Button) child).getY());
                }
            }
            for (GuiEventListener child : children()) {
                if (child instanceof AbstractWidget) {
                    AbstractWidget widget = (AbstractWidget) child;
                    widget.setY(widget.getY() + (widget.getY() >= last ? 48 : 0) - 24);
                }
            }
            x = resume.getX();
            y = last - 24;
            width = resume.getWidth();
        }
        String[] labels = Hooks.pauseLabels();
        int half = (width - 8) / 2;
        for (int i = 0; i < labels.length; i++) {
            int which = i;
            Button button = addRenderableWidget(Button.builder(Component.literal(labels[i]),
                    pressed -> Hooks.openPause(which)).bounds(x + i % 2 * (half + 8), y + i / 2 * 24, half, 20)
                    .build());
            // Invisível: senão o botão do jogo aparece quadrado por trás dos cantos ao ser clicado.
            button.setAlpha(0.0F);
            yin$buttons.add(button);
        }
    }

    /** A 26.4 não deixa acrescentar desenho solto: o destaque entra no fim do desenho da tela. */
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void yin$highlight(GuiGraphicsExtractor graphics, CallbackInfo info) {
        for (int i = 0; i < yin$buttons.size(); i++) {
            if (children().contains(yin$buttons.get(i))) {
                yin$draw(new GameCanvas(graphics, Minecraft.getInstance().font), yin$buttons.get(i), i == 0);
            }
        }
    }

    /** Como na 1.8.9 e no protótipo: sem os botões de feedback e de reportar problemas. */
    private void yin$dropFeedback() {
        List<Button> extra = new ArrayList<>();
        for (GuiEventListener child : children()) {
            if (child instanceof Button && ((Button) child).getMessage().getContents() instanceof TranslatableContents) {
                String key = ((TranslatableContents) ((Button) child).getMessage().getContents()).getKey();
                if (key.equals("menu.sendFeedback") || key.equals("menu.reportBugs")
                        || key.equals("menu.feedback")) {
                    extra.add((Button) child);
                }
            }
        }
        int row = -1;
        for (Button button : extra) {
            row = button.getY();
            removeWidget(button);
        }
        if (row < 0) {
            return;
        }
        // Sobrou um vizinho na linha (os links do servidor): ele ocupa a linha toda.
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget && ((AbstractWidget) child).getY() == row) {
                for (Button button : extra) {
                    AbstractWidget left = (AbstractWidget) child;
                    int from = Math.min(left.getX(), button.getX());
                    int to = Math.max(left.getX() + left.getWidth(), button.getX() + button.getWidth());
                    left.setX(from);
                    left.setWidth(to - from);
                }
                return;
            }
        }
        for (GuiEventListener child : children()) {
            if (child instanceof AbstractWidget && ((AbstractWidget) child).getY() > row) {
                ((AbstractWidget) child).setY(((AbstractWidget) child).getY() - 24);
            }
        }
    }

    private static void yin$draw(Canvas canvas, Button button, boolean primary) {
        int x = button.getX();
        int y = button.getY();
        int width = button.getWidth();
        int height = button.getHeight();
        boolean hover = button.isHighlighted();
        int fill = primary ? hover ? Shapes.mix(Theme.ACCENT, 0xFFFFFFFF, 0.16F) : Theme.ACCENT
                : hover ? Theme.CONTROL_HOVER : Theme.CONTROL;
        Shapes.rounded(canvas, x, y, width, height, Theme.RADIUS, fill);
        String text = button.getMessage().getString();
        canvas.text(text, x + (width - canvas.textWidth(text)) / 2, y + (height - 8) / 2, primary ? Theme.ON_ACCENT : Theme.TEXT, false);
    }
}
