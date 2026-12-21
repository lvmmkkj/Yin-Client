package com.yinclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Seleção de uma opção entre várias. */
public class ModeSetting extends Setting<String> {

    private final List<String> modes;

    public ModeSetting(String name, String defaultValue, String... modes) {
        super(name, defaultValue);
        this.modes = Collections.unmodifiableList(Arrays.asList(modes.clone()));
        if (!this.modes.contains(defaultValue)) {
            throw new IllegalArgumentException("Modo padrão ausente em " + name);
        }
    }

    public List<String> getModes() {
        return modes;
    }

    public void cycle() {
        set(modes.get((modes.indexOf(get()) + 1) % modes.size()));
    }

    @Override
    protected String sanitize(String candidate) {
        return modes.contains(candidate) ? candidate : get();
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isString()) {
            // Perfis antigos guardam o nome que o item tinha antes.
            String value = json.getAsString();
            set("Óculos escuros".equals(value) ? "Thug Life" : value);
        }
    }
}
