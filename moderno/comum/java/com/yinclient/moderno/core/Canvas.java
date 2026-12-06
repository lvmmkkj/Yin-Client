package com.yinclient.moderno.core;

/** O que o client precisa desenhar; cada versão do jogo fornece a sua implementação. */
public interface Canvas {

    int FONT_HEIGHT = 9;

    void fill(int x, int y, int width, int height, int argb);

    void text(String text, int x, int y, int argb, boolean shadow);

    int textWidth(String text);

    /** Ícone de um item do jogo, com 16 de lado. */
    void item(Object stack, int x, int y);

    /** Desloca e escala o que for desenhado até o {@link #pop()} correspondente. */
    void push(float x, float y, float scale);

    void pop();
}
