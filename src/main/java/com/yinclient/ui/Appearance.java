package com.yinclient.ui;

import com.yinclient.module.Category;
import com.yinclient.module.Module;
import com.yinclient.render.Theme;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import org.lwjgl.input.Keyboard;

/**
 * Aparência dos menus. É um módulo oculto, fora do catálogo, para as escolhas serem
 * gravadas no perfil ativo como qualquer outra configuração.
 */
public class Appearance extends Module {

    private static final String LIST = "Lista";
    private static final String CARDS = "Cartões";
    private static final String COMPACT = "Compacto";
    private static final String NORMAL = "Normal";
    private static final String LARGE = "Grande";

    private static final String CUSTOM = "Personalizada";
    /** Cores prontas; nenhuma em tom de verde. */
    private static final String[] PRESETS = {"Índigo", "Violeta", "Ciano", "Rosa", "Âmbar", "Coral", "Prata",
            CUSTOM};
    private static final int[] PRESET_COLORS = {0xFF6C8CFF, 0xFF9B7BFF, 0xFF4CC3F0, 0xFFF272B6, 0xFFF2B35C,
            0xFFF0746E, 0xFFD5D9E4};

    private final ModeSetting palette = register(new ModeSetting("Tema", Theme.DARK, Theme.DARK, Theme.BLACK,
            Theme.BLUE, Theme.GRAPHITE, Theme.PLUM));
    private final ModeSetting preset = register(new ModeSetting("Cor de destaque", PRESETS[0], PRESETS));
    private final ColorSetting accent = register(new ColorSetting("Cor personalizada", 0xFF6C8CFF));
    private final BooleanSetting border = register(new BooleanSetting("Borda fina no menu", true));
    private final ModeSetting layout = register(new ModeSetting("Layout dos módulos", LIST, LIST, CARDS));
    private final ModeSetting size = register(new ModeSetting("Tamanho do menu", NORMAL, NORMAL, LARGE, COMPACT));
    private final KeybindSetting menuKey = register(new KeybindSetting("Tecla do menu", Keyboard.KEY_RSHIFT));
    private final BooleanSetting mainMenu = register(new BooleanSetting("Tela inicial do Yin", true));
    private final BooleanSetting icons = register(new BooleanSetting("Ícones", true));
    private final NumberSetting opacity = register(new NumberSetting("Opacidade do menu (%)", 96, 60, 100, 2));
    private final NumberSetting overlay = register(new NumberSetting("Escurecer o jogo (%)", 40, 0, 80, 5));
    private final NumberSetting radius = register(new NumberSetting("Cantos do menu", 8, 0, 12, 1));

    private static final String SUBTLE = "Sutil";
    private static final String STRONG = "Forte";
    private static final String OFF = "Desligado";

    private final ModeSetting snap = register(
            new ModeSetting("Alinhamento no HUD Editor", SUBTLE, SUBTLE, STRONG, OFF));
    private final BooleanSetting animations = register(new BooleanSetting("Animações", true));
    private final BooleanSetting toasts = register(new BooleanSetting("Aviso ao usar atalhos", true));

    private final BooleanSetting updates = register(new BooleanSetting("Atualizar o client sozinho", true));

    public Appearance() {
        super("Aparência do menu", "Cores, layout e tamanho do menu do client.", Category.UTILITY);
    }

    @Override
    public boolean isVisible() {
        return false;
    }

    public boolean updatesItself() {
        return updates.get();
    }

    /** Chamado a cada quadro pelas telas do client, o que também anima o modo RGB. */
    public void applyTheme() {
        Motion.setEnabled(animations.get());
        Theme.apply(palette.get(), accentColor(), opacity.get().intValue(), overlay.get().intValue(),
                radius.get().intValue());
    }

    private int accentColor() {
        for (int i = 0; i < PRESET_COLORS.length; i++) {
            if (PRESETS[i].equals(preset.get())) {
                return PRESET_COLORS[i];
            }
        }
        return accent.current();
    }

    /** Distância, em pixels, em que um elemento do HUD se alinha; zero não alinha. */
    public int snapDistance() {
        return OFF.equals(snap.get()) ? 0 : STRONG.equals(snap.get()) ? 4 : 2;
    }

    public String snapName() {
        return snap.get();
    }

    public void cycleSnap() {
        snap.cycle();
    }

    public boolean showToasts() {
        return toasts.get();
    }

    public boolean showBorder() {
        return border.get();
    }

    public boolean listLayout() {
        return LIST.equals(layout.get());
    }

    public KeybindSetting getMenuKey() {
        return menuKey;
    }

    /** Sem tecla escolhida, vale o Right Shift: o menu nunca fica inacessível. */
    public int menuKey() {
        return menuKey.get() == KeybindSetting.NONE ? Keyboard.KEY_RSHIFT : menuKey.get();
    }

    public boolean customMainMenu() {
        return mainMenu.get();
    }

    public boolean showIcons() {
        return icons.get();
    }

    public int menuWidth() {
        return COMPACT.equals(size.get()) ? 370 : LARGE.equals(size.get()) ? 490 : 420;
    }

    public int menuHeight() {
        return COMPACT.equals(size.get()) ? 232 : LARGE.equals(size.get()) ? 310 : 260;
    }
}
