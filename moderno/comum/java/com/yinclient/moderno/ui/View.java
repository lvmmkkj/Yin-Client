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

    /** Chamado quando a tela deixa de ser mostrada. */
    default void closed() {
    }
}
