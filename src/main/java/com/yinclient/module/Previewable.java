package com.yinclient.module;

/** Módulo que mostra uma prévia ao vivo na tela de configurações. */
public interface Previewable {

    /** Maior distância do centro que o desenho alcança, para a prévia caber no painel. */
    int previewRadius();

    /** Desenha a prévia centrada no ponto dado. */
    void drawPreview(int centerX, int centerY);
}
