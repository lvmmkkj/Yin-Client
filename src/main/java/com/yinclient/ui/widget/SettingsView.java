package com.yinclient.ui.widget;

import com.yinclient.module.Module;
import com.yinclient.module.Previewable;
import com.yinclient.module.hud.HudModule;
import com.yinclient.render.RenderUtils;
import com.yinclient.render.Theme;
import com.yinclient.setting.BooleanSetting;
import com.yinclient.setting.ColorSetting;
import com.yinclient.setting.KeybindSetting;
import com.yinclient.setting.ModeSetting;
import com.yinclient.setting.NumberSetting;
import com.yinclient.setting.Setting;
import com.yinclient.setting.StringSetting;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Configurações de um módulo, aberta pelo botão {@code >}. */
public final class SettingsView implements View {

    private static final String[] CHANNELS = {"Opacidade", "Vermelho", "Verde", "Azul"};
    private static final int[] SHIFTS = {24, 16, 8, 0};
    /** Cores prontas: branco, cinza, vermelho, laranja, amarelo, verde, ciano, azul, roxo, rosa. */
    private static final int[] PRESETS = {0xFFFFFF, 0x9AA0AA, 0xFF5555, 0xFF9F43, 0xFFE14D,
            0x55E07A, 0x22D3EE, 0x4C8DFF, 0xA675FF, 0xFF6FBF};
    private static final List<String> PLACEMENT = Arrays.asList("Escala", "Largura (%)", "Alinhamento", "X", "Y");

    /** Parte das configurações mostrada; o HUD Editor separa um elemento em abas. */
    public enum Section {
        ALL, OPTIONS, STYLE, PLACEMENT
    }

    private final Module module;
    private final Runnable back;
    private final Map<StringSetting, TextInput> inputs = new HashMap<StringSetting, TextInput>();
    /** Cores abertas para edição; fechadas, ocupam uma linha só. */
    private final Set<ColorSetting> openColors = new HashSet<ColorSetting>();

    private Section section = Section.ALL;

    public void setSection(Section section) {
        this.section = section;
    }

    private boolean shows(HudModule hud, Setting<?> setting) {
        if (section == Section.ALL) {
            return true;
        }
        if (!hud.isCommonSetting(setting)) {
            return section == Section.OPTIONS;
        }
        return section == (PLACEMENT.contains(setting.getName()) ? Section.PLACEMENT : Section.STYLE);
    }

    public SettingsView(Module module, Runnable back) {
        this.module = module;
        this.back = back;
    }

    /** O módulo, quando ele tem uma prévia ao vivo; senão {@code null}. */
    public Previewable getPreview() {
        return module instanceof Previewable ? (Previewable) module : null;
    }

    /** Só as linhas de configuração, sem cabeçalho: o painel lateral do menu já mostra nome e descrição. */
    public int drawBody(Canvas canvas, int x, int y, int width) {
        int offset = 0;
        if (module.isVisible()) {
            offset += keybind(canvas, module.getKeybind(), x, y, width) + Theme.GAP;
        }
        for (Setting<?> setting : module.getSettings()) {
            if (module.listed(setting)) {
                offset += setting(canvas, setting, x, y + offset, width) + Theme.GAP;
            }
        }
        return Math.max(0, offset - Theme.GAP);
    }

    @Override
    public int draw(Canvas canvas, int x, int y, int width) {
        int backWidth = canvas.buttonWidth("<");
        canvas.button(x, y, backWidth, "<", false, (mx, b) -> back.run());
        // A aparência não é um módulo que se liga, nem tem atalho.
        boolean switchable = module.isVisible() && !module.locked() && module.inMenu();
        int stateWidth = switchable ? Theme.SWITCH_WIDTH : 0;
        if (switchable) {
            canvas.toggle(x + width - stateWidth, y, module, module.isEnabled(), (mx, b) -> module.toggle());
        }

        int textX = x + backWidth + Theme.PADDING;
        int textWidth = width - backWidth - stateWidth - 2 * Theme.PADDING;
        int offset = canvas.text(module.getName(), textX, y + 3, textWidth, Theme.TEXT) + 5;
        offset += canvas.text(module.getDescription(), textX, y + offset, textWidth, Theme.TEXT_MUTED);
        offset += Theme.PADDING;

        if (switchable && (section == Section.ALL || section == Section.OPTIONS)) {
            offset += keybind(canvas, module.getKeybind(), x, y + offset, width) + Theme.GAP;
        }
        if (module instanceof HudModule) {
            HudModule hud = (HudModule) module;
            for (boolean common : new boolean[]{false, true}) {
                boolean titled = false;
                for (Setting<?> setting : module.getSettings()) {
                    if (hud.isCommonSetting(setting) != common || !shows(hud, setting)) {
                        continue;
                    }
                    if (!titled && section == Section.ALL) {
                        canvas.font.drawString(common ? "Aparência e posição" : "Opções", x + 2,
                                y + offset + Theme.GAP, Theme.ACCENT);
                        offset += Canvas.LINE + 2 * Theme.GAP;
                        titled = true;
                    }
                    offset += setting(canvas, setting, x, y + offset, width) + Theme.GAP;
                }
            }
        } else {
            for (Setting<?> setting : module.getSettings()) {
                if (module.listed(setting)) {
                    offset += setting(canvas, setting, x, y + offset, width) + Theme.GAP;
                }
            }
        }
        return offset - Theme.GAP;
    }

    /** Linha de uma única configuração, para telas que montam o próprio layout. */
    public int setting(Canvas canvas, Setting<?> setting, int x, int y, int width) {
        if (setting instanceof BooleanSetting) {
            BooleanSetting bool = (BooleanSetting) setting;
            int control = Theme.SWITCH_WIDTH;
            int height = card(canvas, setting.getName(), x, y, width, control);
            canvas.toggle(x + width - Theme.PADDING - control, controlY(y, height), bool, bool.get(),
                    (mx, b) -> bool.toggle());
            return height;
        }
        if (setting instanceof NumberSetting) {
            NumberSetting number = (NumberSetting) setting;
            double range = number.getMax() - number.getMin();
            String value = format(number.get());
            int valueWidth = Math.max(canvas.font.getStringWidth(format(number.getMax())),
                    canvas.font.getStringWidth(value));
            int slider = width / 3;
            int height = card(canvas, setting.getName(), x, y, width, slider + valueWidth + Theme.PADDING);
            int sliderX = x + width - Theme.PADDING - slider;
            canvas.font.drawString(value, sliderX - Theme.PADDING - canvas.font.getStringWidth(value),
                    controlY(y, height) + 3, Theme.TEXT);
            canvas.slider(sliderX, controlY(y, height), slider,
                    range == 0 ? 0 : (number.get() - number.getMin()) / range,
                    fraction -> number.set(number.getMin() + fraction * range));
            return height;
        }
        if (setting instanceof ModeSetting) {
            ModeSetting mode = (ModeSetting) setting;
            int control = 0;
            for (String option : mode.getModes()) {
                control = Math.max(control, canvas.buttonWidth(option));
            }
            int height = card(canvas, setting.getName(), x, y, width, control);
            canvas.button(x + width - Theme.PADDING - control, controlY(y, height), control, mode.get(), false,
                    (mx, b) -> mode.cycle());
            return height;
        }
        if (setting instanceof KeybindSetting) {
            return keybind(canvas, (KeybindSetting) setting, x, y, width);
        }
        if (setting instanceof StringSetting) {
            StringSetting string = (StringSetting) setting;
            int control = width / 2;
            int height = card(canvas, setting.getName(), x, y, width, control);
            TextInput input = inputs.computeIfAbsent(string,
                    s -> new TextInput(s.get(), s.getMaxLength(), s::set));
            canvas.textBox(x + width - Theme.PADDING - control, controlY(y, height), control, input,
                    string.get(), "vazio", (mx, b) -> {
                        input.set(string.get());
                        canvas.focus.input = input;
                    });
            return height;
        }
        if (setting instanceof ColorSetting) {
            return color(canvas, (ColorSetting) setting, x, y, width);
        }
        return card(canvas, setting.getName(), x, y, width, 0);
    }

    private int keybind(Canvas canvas, KeybindSetting keybind, int x, int y, int width) {
        int control = Math.max(canvas.buttonWidth("Tecla"), canvas.buttonWidth(canvas.keyName(keybind)));
        int height = card(canvas, keybind.getName(), x, y, width, control);
        canvas.keybindButton(x + width - Theme.PADDING - control, controlY(y, height), control, keybind);
        return height;
    }

    private int color(Canvas canvas, ColorSetting color, int x, int y, int width) {
        int row = Theme.CONTROL_HEIGHT + Theme.GAP;
        boolean open = openColors.contains(color);
        int swatch = 28;
        int arrow = canvas.buttonWidth("-");
        Canvas.Click expand = (mx, b) -> {
            if (!openColors.remove(color)) {
                openColors.add(color);
            }
        };
        if (!open) {
            int closed = card(canvas, color.getName(), x, y, width, swatch + Theme.GAP + arrow);
            int right = x + width - Theme.PADDING;
            swatch(color, right - arrow - Theme.GAP - swatch, controlY(y, closed), swatch);
            canvas.area(x, y, width, closed, expand);
            canvas.button(right - arrow, controlY(y, closed), arrow, "+", false, expand);
            return closed;
        }
        // No modo RGB só a opacidade continua ajustável.
        int channels = color.isRainbow() ? 1 : CHANNELS.length;
        int height = 2 * Theme.PADDING + (channels + 3) * row - Theme.GAP;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, Theme.SURFACE);
        canvas.font.drawString(color.getName(), x + Theme.PADDING, y + Theme.PADDING + 3, Theme.TEXT);
        int right = x + width - Theme.PADDING;
        swatch(color, right - arrow - Theme.GAP - swatch, y + Theme.PADDING, swatch);
        canvas.button(right - arrow, y + Theme.PADDING, arrow, "-", false, expand);

        int labelWidth = 0;
        for (String channel : CHANNELS) {
            labelWidth = Math.max(labelWidth, canvas.font.getStringWidth(channel));
        }
        int sliderX = x + 2 * Theme.PADDING + labelWidth;
        int sliderWidth = x + width - Theme.PADDING - sliderX;
        int rainbowY = y + Theme.PADDING + row;
        canvas.font.drawString("Modo RGB (arco-íris)", x + Theme.PADDING, rainbowY + 3, Theme.TEXT_MUTED);
        canvas.toggle(x + width - Theme.PADDING - Theme.SWITCH_WIDTH, rainbowY, color, color.isRainbow(),
                (mx, b) -> color.setRainbow(!color.isRainbow()));
        for (int i = 0; i < channels; i++) {
            int shift = SHIFTS[i];
            int rowY = y + Theme.PADDING + (i + 2) * row;
            canvas.font.drawString(CHANNELS[i], x + Theme.PADDING, rowY + 3, Theme.TEXT_MUTED);
            canvas.slider(sliderX, rowY, sliderWidth, (color.get() >>> shift & 0xFF) / 255.0,
                    fraction -> color.set(color.get() & ~(0xFF << shift)
                            | (int) Math.round(fraction * 255) << shift));
        }
        int presetY = y + Theme.PADDING + (channels + 2) * row;
        int cell = (width - 2 * Theme.PADDING) / PRESETS.length;
        for (int i = 0; i < PRESETS.length; i++) {
            int rgb = PRESETS[i];
            int cellX = x + Theme.PADDING + i * cell;
            RenderUtils.rect(cellX, presetY, cell - 2, Theme.CONTROL_HEIGHT, 0xFF000000 | rgb);
            // A opacidade escolhida continua; o modo RGB sai, senão a cor não apareceria.
            canvas.area(cellX, presetY, cell - 2, Theme.CONTROL_HEIGHT, (mx, b) -> {
                color.setRainbow(false);
                color.set(color.get() & 0xFF000000 | rgb);
            });
        }
        return height;
    }

    private static void swatch(ColorSetting color, int x, int y, int width) {
        RenderUtils.rect(x, y, width, Theme.CONTROL_HEIGHT, color.current());
        RenderUtils.border(x, y, width, Theme.CONTROL_HEIGHT, Theme.BORDER);
    }

    /** Fundo e nome de uma configuração, reservando espaço para o controle à direita. */
    private static int card(Canvas canvas, String name, int x, int y, int width, int controlWidth) {
        int textWidth = width - controlWidth - 3 * Theme.PADDING;
        int textHeight = canvas.wrap(name, textWidth).size() * Canvas.LINE;
        int height = Math.max(textHeight, Theme.CONTROL_HEIGHT) + 2 * Theme.PADDING;
        RenderUtils.roundedRect(x, y, width, height, Theme.RADIUS, Theme.SURFACE);
        canvas.text(name, x + Theme.PADDING, y + (height - textHeight) / 2 + 1, textWidth, Theme.TEXT);
        return height;
    }

    private static int controlY(int y, int height) {
        return y + (height - Theme.CONTROL_HEIGHT) / 2;
    }

    private static String format(double value) {
        return value == Math.rint(value) ? Long.toString((long) value) : Double.toString(value);
    }
}
