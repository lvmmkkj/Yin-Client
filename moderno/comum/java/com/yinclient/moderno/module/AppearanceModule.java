package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.render.Theme;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/**
 * Aparência dos menus das versões novas, como na 1.8.9. Fica fora das listas de módulos e
 * dos perfis prontos; as escolhas são gravadas no perfil ativo como as demais.
 */
public final class AppearanceModule extends YinModule {

    public static final String NAME = "Aparência";

    private static final String[] PRESETS = {"Índigo", "Violeta", "Ciano", "Rosa", "Âmbar", "Coral", "Prata",
            "Personalizada"};
    private static final int[] PRESET_COLORS = {0xFF6C8CFF, 0xFF9B7BFF, 0xFF4CC3F0, 0xFFF272B6, 0xFFF2B35C,
            0xFFF0746E, 0xFFD5D9E4};

    private final ModeSetting palette = register(new ModeSetting("Tema", Theme.DARK, Theme.DARK, Theme.BLACK,
            Theme.BLUE, Theme.GRAPHITE, Theme.PLUM));
    private final ModeSetting preset = register(new ModeSetting("Cor de destaque", PRESETS[0], PRESETS));
    private final ColorSetting accent = register(new ColorSetting("Cor personalizada", 0xFF6C8CFF));
    private static final String COMPACT = "Compacto";
    private static final String NORMAL = "Normal";
    private static final String LARGE = "Grande";

    private final ModeSetting size = register(new ModeSetting("Tamanho do menu", NORMAL, NORMAL, LARGE, COMPACT));
    private static final String LIST = "Lista";
    private static final String CARDS = "Cartões";

    private final ModeSetting layout = register(new ModeSetting("Layout dos módulos", LIST, LIST, CARDS));
    private final NumberSetting opacity =register(new NumberSetting("Opacidade do menu (%)", 96, 60, 100, 2));
    private final NumberSetting overlay = register(new NumberSetting("Escurecer o jogo (%)", 40, 0, 80, 5));
    private final NumberSetting radius = register(new NumberSetting("Cantos do menu", 8, 0, 12, 1));

    public AppearanceModule() {
        super(NAME, Category.UTILITY);
        palette.addListener(value -> applyTheme());
        preset.addListener(value -> applyTheme());
        accent.addListener(value -> applyTheme());
        opacity.addListener(value -> applyTheme());
        overlay.addListener(value -> applyTheme());
        radius.addListener(value -> applyTheme());
        applyTheme();
    }

    @Override
    public boolean hidden() {
        return true;
    }

    /** Aplica as cores e o tamanho escolhidos a todas as telas do client. */
    public void applyTheme() {
        Theme.apply(palette.get(), accentColor(), opacity.get().intValue(), overlay.get().intValue(),
                radius.get().intValue());
    }

    /** Largura do painel de mods, conforme o tamanho escolhido. */
    public int menuWidth() {
        return COMPACT.equals(size.get()) ? 380 : LARGE.equals(size.get()) ? 500 : 440;
    }

    /** Altura do painel de mods, conforme o tamanho escolhido. */
    public int menuHeight() {
        return COMPACT.equals(size.get()) ? 232 : LARGE.equals(size.get()) ? 300 : 264;
    }

    /** Se os módulos aparecem em lista (como na 1.8.9) ou em cartões. */
    public boolean listLayout() {
        return !CARDS.equals(layout.get());
    }

    private int accentColor() {
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            if (PRESETS[i].equals(preset.get())) {
                return PRESET_COLORS[i];
            }
        }
        return accent.current();
    }
}
