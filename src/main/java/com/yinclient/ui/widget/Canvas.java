package com.yinclient.ui.widget;

import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.ui.Motion;
import net.minecraft.client.gui.FontRenderer;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

/**
 * Desenha os controles e registra a área clicável de cada um no mesmo passo, para que
 * clique e desenho nunca usem coordenadas diferentes.
 */
public final class Canvas {

    public interface Click {
        void on(int mouseX, int button);
    }

    private static final class Area {
        final int left;
        final int top;
        final int right;
        final int bottom;
        final Click click;

        Area(int left, int top, int right, int bottom, Click click) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
            this.click = click;
        }

        boolean contains(int x, int y) {
            return x >= left && x < right && y >= top && y < bottom;
        }
    }

    public static final int LINE = 10;

    public final FontRenderer font;
    /** Estado de foco compartilhado entre a tela e as vistas. */
    public final Focus focus;
    private final List<Area> areas = new ArrayList<Area>();
    private int mouseX;
    private int mouseY;
    private int clipTop;
    private int clipBottom;

    public Canvas(FontRenderer font, Focus focus) {
        this.font = font;
        this.focus = focus;
    }

    public void begin(int newMouseX, int newMouseY) {
        areas.clear();
        mouseX = newMouseX;
        mouseY = newMouseY;
        unclip();
    }

    /** Limita verticalmente os cliques ao trecho visível de uma lista rolável. */
    public void clip(int top, int bottom) {
        clipTop = top;
        clipBottom = bottom;
    }

    public void unclip() {
        clipTop = Integer.MIN_VALUE;
        clipBottom = Integer.MAX_VALUE;
    }

    public boolean hovered(int x, int y, int width, int height) {
        return mouseX >= x && mouseX < x + width && mouseY >= Math.max(y, clipTop)
                && mouseY < Math.min(y + height, clipBottom);
    }

    public void area(int x, int y, int width, int height, Click click) {
        int top = Math.max(y, clipTop);
        int bottom = Math.min(y + height, clipBottom);
        if (bottom > top) {
            areas.add(new Area(x, top, x + width, bottom, click));
        }
    }

    public boolean click(int x, int y, int button) {
        for (int i = areas.size() - 1; i >= 0; i--) {
            if (areas.get(i).contains(x, y)) {
                areas.get(i).click.on(x, button);
                return true;
            }
        }
        return false;
    }

    public List<String> wrap(String text, int width) {
        return font.listFormattedStringToWidth(text, Math.max(width, LINE));
    }

    /** Desenha o texto quebrando linhas e devolve a altura ocupada. */
    public int text(String text, int x, int y, int width, int color) {
        List<String> lines = wrap(text, width);
        for (int i = 0; i < lines.size(); i++) {
            font.drawString(lines.get(i), x, y + i * LINE, color);
        }
        return lines.size() * LINE;
    }

    public int buttonWidth(String label) {
        return font.getStringWidth(label) + 12;
    }

    public void button(int x, int y, int width, String label, boolean active, Click click) {
        button(x, y, width, label, active, Theme.TEXT, click);
    }

    public void button(int x, int y, int width, String label, boolean active, int textColor, Click click) {
        int height = Theme.CONTROL_HEIGHT;
        int fill = active ? Theme.ACCENT : hovered(x, y, width, height) ? Theme.CONTROL_HOVER : Theme.CONTROL;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, fill);
        font.drawString(label, x + (width - font.getStringWidth(label)) / 2, y + 3, active ? Theme.ON_ACCENT : textColor);
        area(x, y, width, height, click);
    }

    /** Chave liga/desliga; {@code key} identifica o que ela representa, para animar a troca. */
    public void toggle(int x, int y, Object key, boolean on, Click click) {
        int width = Theme.SWITCH_WIDTH;
        int height = 12;
        int top = y + (Theme.CONTROL_HEIGHT - height) / 2;
        float progress = Motion.progress(key, on);
        int off = hovered(x, y, width, Theme.CONTROL_HEIGHT) ? Theme.CONTROL_HOVER : Theme.CONTROL;
        RenderUtils.roundedRect(x, top, width, height, height / 2, Motion.mix(off, Theme.ACCENT, progress));
        float knob = (height - 4) / 2.0F;
        float centerX = x + 2 + knob + progress * (width - height);
        RenderUtils.circle(centerX, top + height / 2.0F, knob, Motion.mix(Theme.TEXT_MUTED, Theme.ON_ACCENT, progress));
        area(x, y, width, Theme.CONTROL_HEIGHT, click);
    }

    /** Botão sem ação, para uma opção que não se aplica. */
    public void disabledButton(int x, int y, int width, String label) {
        int height = Theme.CONTROL_HEIGHT;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, Theme.SIDEBAR);
        font.drawString(label, x + (width - font.getStringWidth(label)) / 2, y + 3, Theme.BORDER);
        // Absorve o clique para ele não ligar o módulo do cartão por baixo.
        area(x, y, width, height, (mx, b) -> {
        });
    }

    public String keyName(KeybindSetting keybind) {
        if (focus.capturing == keybind) {
            return "...";
        }
        String name = keybind.get() == KeybindSetting.NONE ? null : Keyboard.getKeyName(keybind.get());
        return name == null ? "Tecla" : name;
    }

    public void keybindButton(int x, int y, int width, KeybindSetting keybind) {
        button(x, y, width, keyName(keybind), focus.capturing == keybind, (mx, b) -> {
            if (b == 1) {
                keybind.set(KeybindSetting.NONE);
            } else {
                focus.capturing = keybind;
            }
        });
    }

    public void textBox(int x, int y, int width, TextInput input, String shown, String placeholder, Click click) {
        int height = Theme.CONTROL_HEIGHT;
        boolean focused = input != null && focus.input == input;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, Theme.CONTROL);
        if (focused) {
            RenderUtils.roundedBorder(x, y, width, height, Theme.RADIUS, Theme.ACCENT);
        }
        int room = width - 10;
        if (shown.isEmpty() && !focused) {
            font.drawString(font.trimStringToWidth(placeholder, room), x + 4, y + 3, Theme.TEXT_MUTED);
        } else {
            // Em edição mostra o final, onde está o cursor; fora dela, o começo.
            String tail = font.trimStringToWidth(shown, room, focused);
            boolean blink = focused && System.currentTimeMillis() / 500 % 2 == 0;
            font.drawString(blink ? tail + "_" : tail, x + 4, y + 3, Theme.TEXT);
        }
        area(x, y, width, height, click);
    }

    public void slider(int x, int y, int width, double fraction, DoubleConsumer onChange) {
        int height = Theme.CONTROL_HEIGHT;
        RenderUtils.roundedRect(x, y + height / 2 - 2, width, 4, 2, Theme.CONTROL_HOVER);
        int filled = (int) Math.round(width * Math.max(0, Math.min(1, fraction)));
        if (filled > 0) {
            RenderUtils.roundedRect(x, y + height / 2 - 2, filled, 4, 2, Theme.ACCENT);
        }
        int knob = 8;
        RenderUtils.roundedRect(x + Math.max(0, Math.min(filled - knob / 2, width - knob)), y + (height - knob) / 2,
                knob, knob, knob / 2, Theme.TEXT);
        area(x, y, width, height, (mx, b) -> {
            focus.drag = position -> onChange.accept(Math.max(0, Math.min(1, (position - x) / (double) width)));
            focus.drag.accept(mx);
        });
    }
}
