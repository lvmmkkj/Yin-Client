package com.yinclient.moderno.core;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/** Chat, teclado, arquivos e dados da conta, para os módulos de utilidades. */
public interface Social {

    /** Verdadeiro com a tecla de código {@code code} pressionada; zero é nenhuma. */
    boolean codeDown(int code);

    String codeName(int code);

    String nickname();

    /** Nomes dos jogadores da lista do servidor. */
    List<String> onlineNames();

    float health();

    String gameVersion();

    String clientVersion();

    Path gameDirectory();

    /** Envia ao servidor; começando com barra, é um comando. */
    void sendChat(String message);

    /** Uma linha do client, com os botões dados. */
    Object line(String text, ChatButton... buttons);

    /** Mostra a linha no chat, só para o jogador. */
    void tell(Object line);

    String clipboard();

    void clipboard(String text);

    void openFile(Path path);

    void openLink(String address);

    /** Executa na thread do jogo. */
    void runLater(Runnable task);

    /** Carrega uma imagem PNG; só na thread do jogo. */
    Picture picture(byte[] png) throws IOException;
}
