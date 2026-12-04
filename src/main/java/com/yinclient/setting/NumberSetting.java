package com.yinclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Número com mínimo, máximo e passo. */
public class NumberSetting extends Setting<Double> {

    private final double min;
    private final double max;
    private final double step;

    public NumberSetting(String name, double defaultValue, double min, double max, double step) {
        super(name, defaultValue);
        if (min > max || step <= 0 || defaultValue < min || defaultValue > max) {
            throw new IllegalArgumentException("Limites inválidos para " + name);
        }
        this.min = min;
        this.max = max;
        this.step = step;
    }

    public double getMin() {
        return min;
    }

    public double getMax() {
        return max;
    }

    public double getStep() {
        return step;
    }

    public float getFloat() {
        return get().floatValue();
    }

    @Override
    protected Double sanitize(Double candidate) {
        if (candidate.isNaN() || candidate.isInfinite()) {
            return get();
        }
        double snapped = min + Math.round((candidate - min) / step) * step;
        double rounded = BigDecimal.valueOf(snapped).setScale(6, RoundingMode.HALF_UP).doubleValue();
        return Math.max(min, Math.min(max, rounded));
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            set(json.getAsDouble());
        }
    }
}
