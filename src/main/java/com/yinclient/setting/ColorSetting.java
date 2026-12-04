package com.yinclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.awt.Color;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Cor ARGB com modo RGB (arco-íris), gravada como "#AARRGGBB" ou "#AARRGGBB:RGB".
 * {@link #get()} é a cor escolhida; para desenhar, use {@link #current()}.
 */
public class ColorSetting extends Setting<Integer> {

    /** Duração de uma volta completa pelas cores. */
    static final long CYCLE_MILLIS = 4000;

    private static final String RAINBOW_SUFFIX = ":RGB";
    private static final Pattern FORMAT = Pattern.compile("#([0-9a-fA-F]{8})(" + RAINBOW_SUFFIX + ")?");

    private boolean rainbow;

    public ColorSetting(String name, int defaultArgb) {
        super(name, defaultArgb);
    }

    public boolean isRainbow() {
        return rainbow;
    }

    public void setRainbow(boolean value) {
        if (rainbow != value) {
            rainbow = value;
            notifyListeners();
        }
    }

    /** Cor a desenhar neste instante. */
    public int current() {
        return rainbow ? rainbow(get(), System.currentTimeMillis()) : get();
    }

    /** Cor do arco-íris no instante dado, mantendo a opacidade de {@code base}. */
    public static int rainbow(int base, long millis) {
        float hue = (millis % CYCLE_MILLIS) / (float) CYCLE_MILLIS;
        return base & 0xFF000000 | Color.HSBtoRGB(hue, 0.75F, 1.0F) & 0x00FFFFFF;
    }

    @Override
    public void reset() {
        setRainbow(false);
        super.reset();
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(String.format("#%08X", get()) + (rainbow ? RAINBOW_SUFFIX : ""));
    }

    @Override
    public void fromJson(JsonElement json) {
        if (!json.isJsonPrimitive()) {
            return;
        }
        Matcher matcher = FORMAT.matcher(json.getAsString());
        if (matcher.matches()) {
            set((int) Long.parseLong(matcher.group(1), 16));
            setRainbow(matcher.group(2) != null);
        }
    }
}
