package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ModeSetting;

import java.util.function.IntSupplier;
import java.util.function.Supplier;

/** Elemento de uma única linha de texto. */
class TextHud extends Hud {

    private static final int PADDING = 4;

    private final ModeSetting format = register(new ModeSetting("Formato do texto", TextFormat.STANDARD,
            TextFormat.STANDARD, TextFormat.BRACKETS, TextFormat.COLON, TextFormat.VALUE));
    private final String label;
    private final String widest;
    private final Supplier<String> value;
    private final Supplier<String> standard;

    TextHud(String name, Category category, double x, double y, String label, String widest,
            Supplier<String> value, Supplier<String> standard) {
        super(name, category, x, y);
        this.label = label;
        this.widest = widest;
        this.value = value;
        this.standard = standard;
    }

    private BooleanSetting tinting;
    private IntSupplier tint;

    /** Cor própria do texto, ligada por uma opção; 0 usa a cor escolhida. */
    TextHud tinted(String option, IntSupplier color) {
        tinting = register(new BooleanSetting(option, true));
        tint = color;
        return this;
    }

    private String shown() {
        return TextFormat.apply(format.get(), label, value.get(), standard.get());
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        String reserve = TextFormat.apply(format.get(), label, widest, widest);
        // Largura mínima: FPS, ping e cronômetro ficam com caixas do mesmo tamanho.
        return Math.max(56, Math.max(canvas.textWidth(reserve), canvas.textWidth(shown())) + 2 * PADDING);
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Canvas.FONT_HEIGHT + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        int own = tinting != null && tinting.get() ? tint.getAsInt() : 0;
        if (own == 0) {
            centered(canvas, shown(), 0, PADDING + 1, contentWidth(canvas));
        } else {
            centered(canvas, shown(), 0, PADDING + 1, contentWidth(canvas), own);
        }
    }
}
