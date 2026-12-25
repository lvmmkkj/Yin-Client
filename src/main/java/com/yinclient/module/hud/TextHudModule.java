package com.yinclient.module.hud;

import com.yinclient.module.Category;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.StringSetting;
import net.minecraft.client.gui.FontRenderer;

/** Elemento de HUD formado por uma única linha de texto, com rótulo e formato editáveis. */
public abstract class TextHudModule extends HudModule {

    private static final int PADDING = 4;

    private final ModeSetting format = register(new ModeSetting("Formato do texto", TextFormat.STANDARD,
            TextFormat.STANDARD, TextFormat.BRACKETS, TextFormat.COLON, TextFormat.VALUE));
    private final StringSetting title;
    private final String defaultTitle;

    protected TextHudModule(String name, String description, Category category, double defaultX, double defaultY,
                            String defaultTitle) {
        super(name, description, category, defaultX, defaultY);
        this.defaultTitle = defaultTitle;
        title = register(new StringSetting("Rótulo (& = cor)", defaultTitle, 32));
    }

    /** O dado mostrado, sem o rótulo. */
    protected abstract String value();

    /** Valor mais largo esperado, para a caixa não oscilar enquanto ele muda. */
    protected abstract String widestValue();

    /** Texto do formato padrão; por omissão, só o valor. */
    protected String standard(String label, String value) {
        return value;
    }

    /** Cor do texto, ou {@code null} para usar a cor escolhida nas configurações. */
    protected Integer labelColor() {
        return null;
    }

    private String compose(String value) {
        String label = TextFormat.colorize(title.get());
        return TextFormat.compose(format.get(), label, !title.get().equals(defaultTitle), value,
                standard(label, value));
    }

    @Override
    protected int contentWidth(FontRenderer font) {
        // Largura mínima: FPS, ping e cronômetro ficam com caixas do mesmo tamanho.
        return Math.max(56, Math.max(font.getStringWidth(compose(widestValue())),
                font.getStringWidth(compose(value()))) + 2 * PADDING);
    }

    @Override
    protected int contentHeight(FontRenderer font) {
        return font.FONT_HEIGHT + 2 * PADDING;
    }

    @Override
    protected void drawContent(FontRenderer font) {
        String shown = compose(value());
        int width = contentWidth(font);
        box(0, 0, width, contentHeight(font));
        int x = (width - font.getStringWidth(shown)) / 2;
        Integer override = labelColor();
        if (override == null) {
            text(font, shown, x, PADDING + 1);
        } else {
            text(font, shown, x, PADDING + 1, override);
        }
    }
}
