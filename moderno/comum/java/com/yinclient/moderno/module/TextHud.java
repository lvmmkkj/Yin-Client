package com.yinclient.moderno.module;

import com.yinclient.moderno.core.Canvas;
import com.yinclient.module.Category;
import com.yinclient.module.hud.TextFormat;
import com.yinclient.setting.ModeSetting;

import java.util.function.Supplier;

/** Elemento de uma única linha de texto. */
final class TextHud extends Hud {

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

    private String shown() {
        return TextFormat.apply(format.get(), label, value.get(), standard.get());
    }

    @Override
    protected int contentWidth(Canvas canvas) {
        String reserve = TextFormat.apply(format.get(), label, widest, widest);
        return Math.max(canvas.textWidth(reserve), canvas.textWidth(shown())) + 2 * PADDING;
    }

    @Override
    protected int contentHeight(Canvas canvas) {
        return Canvas.FONT_HEIGHT + 2 * PADDING;
    }

    @Override
    protected void drawContent(Canvas canvas) {
        box(canvas, 0, 0, contentWidth(canvas), contentHeight(canvas));
        centered(canvas, shown(), 0, PADDING + 1, contentWidth(canvas));
    }
}
