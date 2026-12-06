package com.yinclient.moderno.core;

import com.yinclient.moderno.ui.View;

import java.nio.file.Path;

/** Acesso ao jogo, implementado por versão. */
public interface Platform extends Performance, Gameplay, Scene, Social, Menus {

    Path configDirectory();

    /** Verdadeiro com um jogador dentro de um mundo. */
    boolean inWorld();

    /** Verdadeiro quando o HUD do client não deve aparecer (F1 ou F3). */
    boolean hudHidden();

    /** Verdadeiro com alguma tela do jogo ou do client aberta. */
    boolean screenOpen();

    int fps();

    /** Ping em milissegundos, ou -1 quando desconhecido. */
    int ping();

    /** Endereço do servidor, ou {@code null} no mundo local. */
    String serverAddress();

    double x();

    double y();

    double z();

    /** Giro do jogador em graus, como o jogo informa (0 aponta para o sul). */
    float yaw();

    boolean keyDown(GameKey key);

    /** Nome curto da tecla ligada à ação. */
    String keyName(GameKey key);

    /** Segura ou solta a tecla de correr. */
    void holdSprint(boolean held);

    /** Verdadeiro enquanto a tecla que abre o menu está pressionada. */
    boolean menuKeyDown();

    /** Abre uma tela do client. */
    void open(View view);
}
