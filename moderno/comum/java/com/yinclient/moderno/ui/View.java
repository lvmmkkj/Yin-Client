package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Canvas;

/** Tela do client, independente da versão do jogo. Botão 0 é o esquerdo e 1 o direito. */
public interface View {

    void render(Canvas canvas, int width, int height, int mouseX, int mouseY);

    default void click(int mouseX, int mouseY, int button) {
    }

    default void drag(int mouseX, int mouseY) {
    }

    default void release() {
    }

    /** @param direction 1 para cima, -1 para baixo. */
    default void scroll(int mouseX, int mouseY, int direction) {
    }

    /** As teclas que as telas tratam de um jeito próprio. */
    enum Key {
        ESCAPE, ENTER, BACKSPACE, DELETE, PASTE, LEFT, RIGHT, UP, DOWN, OTHER
    }

    /** @return verdadeiro quando a tela usou a tecla e o jogo não deve tratá-la. */
    default boolean key(int code, Key kind) {
        return false;
    }

    /** Texto digitado. */
    default void typed(String text) {
    }

    /** Chamado quando a tela deixa de ser mostrada. */
    default void closed() {
    }
}
