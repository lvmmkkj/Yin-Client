package com.yinclient.moderno.core;

/** O que o client precisa desenhar; cada versão do jogo fornece a sua implementação. */
public interface Canvas {

    int FONT_HEIGHT = 9;

    void fill(int x, int y, int width, int height, int argb);

    void text(String text, int x, int y, int argb, boolean shadow);

    int textWidth(String text);

    /** Texto do próprio jogo, que guarda as cores e fontes dele. */
    void rich(Object text, int x, int y, int argb, boolean shadow);

    int richWidth(Object text);

    /** Ícone de um item do jogo, com 16 de lado. */
    void item(Object stack, int x, int y);

    /** Imagem carregada por {@link Social#picture}, esticada para o tamanho dado. */
    void picture(Picture picture, int x, int y, int width, int height);

    /** Ícone de um efeito de poção do jogo, em 18x18, pelo nome de tradução ("effect.minecraft.speed"). */
    default void effect(String descriptionId, int x, int y) {
    }

    /** Degradê vertical, do alto para a base. */
    void gradient(int x, int y, int width, int height, int topArgb, int bottomArgb);

    /** Gira o que for desenhado até o {@link #pop()}, em graus, no sentido horário. */
    void turn(float degrees);

    /** Desloca e escala o que for desenhado até o {@link #pop()} correspondente. */
    void push(float x, float y, float scale);

    void pop();

    /** O que vier depois fica acima de tudo já desenhado, até o {@link #pop()} correspondente. */
    void raise();

    /** Corta o desenho seguinte à área dada, em unidades do que estiver na pilha; cada clip pede um unclip. */
    void clip(int x, int y, int width, int height);

    void unclip();
}
