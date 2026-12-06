package com.yinclient.moderno.core;

/** O que a tela inicial pede ao jogo. */
public interface Menus {

    /** Telas do próprio jogo que a tela inicial abre. */
    enum Destination {
        SINGLEPLAYER, MULTIPLAYER, OPTIONS, LANGUAGE, QUIT
    }

    /** Abre a tela do jogo, voltando para a tela atual ao sair dela. */
    void openGame(Destination target);

    /** O som de clique dos botões do jogo. */
    void click();

    /** Altura da janela em pixels. */
    int windowHeight();

    /** Verdadeiro enquanto a tela inicial do jogo está aberta. */
    boolean titleOpen();
}
