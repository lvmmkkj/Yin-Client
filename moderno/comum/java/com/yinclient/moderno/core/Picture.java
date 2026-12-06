package com.yinclient.moderno.core;

/** Imagem carregada no jogo, desenhada por {@link Canvas#picture}. */
public interface Picture {

    int width();

    int height();

    void release();
}
