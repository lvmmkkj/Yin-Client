package com.yinclient.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;

/** Tecla no padrão do LWJGL 2; {@link #NONE} significa sem atalho. */
public class KeybindSetting extends Setting<Integer> {

    public static final int NONE = 0;

    public KeybindSetting(String name, int defaultKey) {
        super(name, defaultKey);
    }

    @Override
    protected Integer sanitize(Integer candidate) {
        return candidate >= 0 && candidate < 256 ? candidate : NONE;
    }

    @Override
    public JsonElement toJson() {
        return new JsonPrimitive(get());
    }

    @Override
    public void fromJson(JsonElement json) {
        if (json.isJsonPrimitive() && json.getAsJsonPrimitive().isNumber()) {
            set(json.getAsInt());
        }
    }
}
