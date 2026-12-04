package com.yinclient.setting;

import com.google.gson.JsonElement;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Configuração tipada de um módulo, com valor padrão e listeners de alteração. */
public abstract class Setting<T> {

    private final String name;
    private final T defaultValue;
    private final List<Consumer<T>> listeners = new CopyOnWriteArrayList<Consumer<T>>();
    private T value;

    protected Setting(String name, T defaultValue) {
        this.name = Objects.requireNonNull(name);
        this.defaultValue = Objects.requireNonNull(defaultValue);
        this.value = defaultValue;
    }

    public String getName() {
        return name;
    }

    public T get() {
        return value;
    }

    public T getDefault() {
        return defaultValue;
    }

    /** Normaliza o valor e avisa os listeners somente se ele mudar. */
    public void set(T newValue) {
        if (newValue == null) {
            return;
        }
        T sanitized = sanitize(newValue);
        if (sanitized.equals(value)) {
            return;
        }
        value = sanitized;
        notifyListeners();
    }

    protected final void notifyListeners() {
        for (Consumer<T> listener : listeners) {
            listener.accept(value);
        }
    }

    public void reset() {
        set(defaultValue);
    }

    public void addListener(Consumer<T> listener) {
        listeners.add(listener);
    }

    /** Ajusta o valor aos limites da configuração. */
    protected T sanitize(T candidate) {
        return candidate;
    }

    public abstract JsonElement toJson();

    /** Valores com tipo inválido são ignorados, mantendo o valor atual. */
    public abstract void fromJson(JsonElement json);
}
