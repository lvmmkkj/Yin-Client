package com.yinclient.moderno.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import com.yinclient.setting.Setting;

/** Tecla no código que o jogo desta versão usa; zero significa sem atalho. */
public class KeySetting extends Setting<Integer> {

    public static final int NONE = 0;

    public KeySetting(String name, int defaultKey) {
        super(name, defaultKey);
    }

    @Override
    protected Integer sanitize(Integer candidate) {
        return candidate >= 0 && candidate < 1024 ? candidate : NONE;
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
