package com.yinclient.module.impl.performance;

import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * Troca temporária de uma opção do jogo, guardando a escolha do jogador. Um valor
 * mudado por fora enquanto a troca está ativa passa a ser a nova escolha dele.
 */
public final class OptionOverride<T> {

    private final Supplier<T> reader;
    private final Consumer<T> writer;
    private final UnaryOperator<T> target;
    private T original;
    private T applied;
    private boolean active;

    /** @param target recebe a escolha do jogador e devolve o valor a usar. */
    public OptionOverride(Supplier<T> reader, Consumer<T> writer, UnaryOperator<T> target) {
        this.reader = reader;
        this.writer = writer;
        this.target = target;
    }

    /** Aplica ou reaplica a troca. Devolve true se o valor em uso mudou. */
    public boolean apply() {
        if (active) {
            sync();
        } else {
            original = reader.get();
            active = true;
        }
        applied = target.apply(original);
        return write(applied);
    }

    /** Devolve a escolha do jogador. Retorna true se o valor em uso mudou. */
    public boolean release() {
        if (!active) {
            return false;
        }
        sync();
        active = false;
        return write(original);
    }

    /** Coloca a escolha do jogador enquanto o jogo grava as opções. */
    public void suspend() {
        if (active) {
            sync();
            writer.accept(original);
        }
    }

    public void resume() {
        if (active) {
            applied = target.apply(original);
            writer.accept(applied);
        }
    }

    private void sync() {
        T current = reader.get();
        if (!current.equals(applied)) {
            original = current;
            applied = current;
        }
    }

    private boolean write(T value) {
        if (value.equals(reader.get())) {
            return false;
        }
        writer.accept(value);
        return true;
    }
}
