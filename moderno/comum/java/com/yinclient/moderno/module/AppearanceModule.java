package com.yinclient.moderno.module;

import com.yinclient.module.Category;
import com.yinclient.render.Theme;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;

/**
 * Aparência dos menus das versões novas, como na 1.8.9. Fica fora das listas de módulos e
 * dos perfis prontos; as escolhas são gravadas no perfil ativo como as demais.
 */
public final class AppearanceModule extends YinModule {

    public static final String NAME = "Aparência";

    private static final String[] PRESETS = {"Yin Mono", "Moonlight Cyan", "Void Amethyst", "Crimson Eclipse", "Índigo", "Violeta", "Ciano", "Rosa", "Âmbar", "Coral", "Prata",
            "Personalizada"};
    private static final int[] PRESET_COLORS = {0xFFE2E8F0, 0xFF38BDF8, 0xFFA78BFA, 0xFFFB7185, 0xFF6C8CFF, 0xFF9B7BFF, 0xFF4CC3F0, 0xFFF272B6, 0xFFF2B35C,
            0xFFF0746E, 0xFFD5D9E4};

    private final ModeSetting palette = register(new ModeSetting("Tema", Theme.DARK, Theme.DARK, Theme.BLACK,
            Theme.BLUE, Theme.GRAPHITE, Theme.PLUM));
    private final ModeSetting preset = register(new ModeSetting("Cor de destaque", PRESETS[0], PRESETS));
    private final ColorSetting accent = register(new ColorSetting("Cor personalizada", 0xFF6C8CFF));
    private static final String COMPACT = "Compacto";
    private static final String NORMAL = "Normal";
    private static final String LARGE = "Grande";

    private final ModeSetting size = register(new ModeSetting("Tamanho do menu", NORMAL, NORMAL, LARGE, COMPACT));

    private final NumberSetting opacity =register(new NumberSetting("Opacidade do menu (%)", 96, 60, 100, 2));
    private final NumberSetting overlay = register(new NumberSetting("Escurecer o jogo (%)", 40, 0, 80, 5));
    private final NumberSetting radius = register(new NumberSetting("Cantos do menu", 12, 0, 12, 1));

    private final BooleanSetting toasts = register(new BooleanSetting("Aviso ao usar atalhos", true));

    public boolean showToasts() {
        return toasts.get();
    }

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

    /** A cor própria só aparece quando é ela que vale. */
    @Override
    public boolean listed(com.yinclient.setting.Setting<?> setting) {
        return setting != accent || PRESETS[PRESETS.length - 1].equals(preset.get());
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
        return COMPACT.equals(size.get()) ? 420 : LARGE.equals(size.get()) ? 600 : 520;
    }

    /** Altura do painel de mods, conforme o tamanho escolhido. */
    public int menuHeight() {
        return COMPACT.equals(size.get()) ? 250 : LARGE.equals(size.get()) ? 350 : 310;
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
