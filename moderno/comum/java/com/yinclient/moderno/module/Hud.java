package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.module.Category;
import com.yinclient.module.hud.HudPosition;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;

/** Módulo com um elemento na tela, com posição, escala e aparência gravadas no perfil. */
public abstract class Hud extends YinModule {

    private static final String FILL = "Fundo";
    private static final String BORDER = "Borda";
    private static final String TEXT = "Texto";

    private boolean editing;
    private final NumberSetting positionX;
    private final NumberSetting positionY;
    private final NumberSetting scale = register(new NumberSetting("Escala", 1.0, 0.5, 3.0, 0.1));
    private final NumberSetting opacity = register(new NumberSetting("Opacidade (%)", 100, 10, 100, 5));
    private final ModeSetting style = register(new ModeSetting("Estilo", FILL, FILL, BORDER, TEXT));
    private final ColorSetting color = register(new ColorSetting("Cor", 0xFFFFFFFF));
    private final ColorSetting background = register(new ColorSetting("Cor do fundo", 0x90000000));
    private final BooleanSetting shadow = register(new BooleanSetting("Sombra no texto", true));

    protected Hud(String name, Category category, double defaultX, double defaultY) {
        super(name, category);
        positionX = register(new NumberSetting("X (%)", defaultX, 0, 100, 0.01));
        positionY = register(new NumberSetting("Y (%)", defaultY, 0, 100, 0.01));
    }

    /** No editor, elementos vazios mostram um exemplo. */
    public final void editing(boolean value) {
        editing = value;
    }

    protected final boolean editing() {
        return editing;
    }

    @Override
    public boolean listed(Setting<?> setting) {
        return setting != positionX && setting != positionY;
    }

    /** Largura do conteúdo sem a escala. */
    /** Falso para o elemento não aparecer no jogo, mesmo com o módulo ligado. */
    public boolean visibleInGame() {
        return true;
    }

    protected abstract int contentWidth(Canvas canvas);

    /** Altura do conteúdo sem a escala. */
    protected abstract int contentHeight(Canvas canvas);

    /** Desenha a partir de (0, 0). */
    protected abstract void drawContent(Canvas canvas);

    public final int width(Canvas canvas) {
        return (int) Math.ceil(contentWidth(canvas) * scale.get());
    }

    public final int height(Canvas canvas) {
        return (int) Math.ceil(contentHeight(canvas) * scale.get());
    }

    public final int x(Canvas canvas, int screenWidth) {
        return HudPosition.toPixels(positionX.get(), screenWidth, width(canvas));
    }

    public final int y(Canvas canvas, int screenHeight) {
        return HudPosition.toPixels(positionY.get(), screenHeight, height(canvas));
    }

    public final void moveTo(Canvas canvas, int x, int y, int screenWidth, int screenHeight) {
        positionX.set(HudPosition.toPercent(x, screenWidth, width(canvas)));
        positionY.set(HudPosition.toPercent(y, screenHeight, height(canvas)));
    }

    public final int scalePercent() {
        return (int) Math.round(scale.get() * 100);
    }

    /** Escala livre, para a alça de canto do editor; fica dentro dos limites da opção. */
    public final void scaleTo(double value) {
        scale.set(value);
    }

    public final double scale() {
        return scale.get();
    }

    public final void adjustScale(int steps) {
        scale.set(scale.get() + steps * scale.getStep());
    }

    public final void draw(Canvas canvas, int screenWidth, int screenHeight) {
        canvas.push(x(canvas, screenWidth), y(canvas, screenHeight), scale.getFloat());
        try {
            drawContent(canvas);
        } finally {
            canvas.pop();
        }
    }

    protected final void box(Canvas canvas, int x, int y, int width, int height) {
        if (FILL.equals(style.get())) {
            int argb = faded(background.current());
            canvas.fill(x + 1, y, width - 2, 1, argb);
            canvas.fill(x, y + 1, width, height - 2, argb);
            canvas.fill(x + 1, y + height - 1, width - 2, 1, argb);
        } else if (BORDER.equals(style.get())) {
            int line = faded(0x80FFFFFF);
            canvas.fill(x + 1, y, width - 2, 1, line);
            canvas.fill(x + 1, y + height - 1, width - 2, 1, line);
            canvas.fill(x, y + 1, 1, height - 2, line);
            canvas.fill(x + width - 1, y + 1, 1, height - 2, line);
        }
    }

    protected final void fill(Canvas canvas, int x, int y, int width, int height, int argb) {
        canvas.fill(x, y, width, height, faded(argb));
    }

    protected final void text(Canvas canvas, String text, int x, int y) {
        canvas.text(text, x, y, faded(color.current()), shadow.get());
    }

    /** Texto do jogo, que mantém as próprias cores; a escolhida vale para o que não tem cor. */
    protected final void rich(Canvas canvas, Object text, int x, int y) {
        canvas.rich(text, x, y, faded(color.current()), shadow.get());
    }

    /** Texto centrado, reduzido quando não couber, para nunca ser cortado. */
    protected final void centered(Canvas canvas, String text, int x, int y, int width) {
        int wide = Math.max(1, canvas.textWidth(text));
        float shrink = Math.min(1.0F, (width - 2) / (float) wide);
        canvas.push(x + (width - wide * shrink) / 2.0F, y, shrink);
        text(canvas, text, 0, 0);
        canvas.pop();
    }

    private int faded(int argb) {
        int alpha = (int) Math.round((argb >>> 24) * opacity.get() / 100.0);
        return argb & 0x00FFFFFF | Math.max(4, alpha) << 24;
    }
}
