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

    /** Linha com cores do jogo ({@code §a}, {@code §l}) e a marca hexadecimal {@code §#RRGGBB}, sem prefixo. */
    default Object rich(String text) {
        return line(text);
    }

    /** Som curto de aviso, com o volume de 0 a 1. */
    default void ping(float volume) {
    }

    /** Mostra a linha no chat, só para o jogador. */
    void tell(Object line);

    String clipboard();

    void clipboard(String text);

    void openFile(Path path);

    void openLink(String address);

    /** Prova à Mojang, com a sessão do jogo, que esta conta é quem diz ser. */
    void prove(String proofId) throws Exception;

    /** Nick e conta de um jogador da lista do servidor ({@code info} é o dado do jogo). */
    String profileName(Object info);

    java.util.UUID profileId(Object info);

    /** Verdadeiro quando a conta em uso é offline (sem sessão da Mojang). */
    boolean offlineAccount();

    /** Nicks de jogadores de servidor offline presentes, fora o próprio. */
    java.util.Collection<String> offlinePlayers();

    /** Executa na thread do jogo. */
    void runLater(Runnable task);

    /** Carrega uma imagem PNG; só na thread do jogo. */
    Picture picture(byte[] png) throws IOException;

    /** Skin do jogador local como PNG, ou {@code null} quando a versão não consegue ler a textura. */
    default byte[] localSkin() {
        return null;
    }
}
