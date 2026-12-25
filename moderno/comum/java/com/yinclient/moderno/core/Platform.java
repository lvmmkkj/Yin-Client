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

    /** Com o chat aberto, {x, y, botão esquerdo apertado} do mouse na tela; fora dele, {@code null}. */
    int[] chatPointer();

    int fps();

    /** Ping em milissegundos, ou -1 quando desconhecido. */
    int ping();

    /** Endereço do servidor, ou {@code null} no mundo local. */
    String serverAddress();

    /** Bioma sob o jogador, como nome do registro ("plains"), ou {@code null} sem dado. */
    String biome();

    /** Identifica a dimensão atual; vazio fora de um mundo. */
    String dimension();

    /** Verdadeiro na tela de morte de um mundo que não é hardcore. */
    boolean canRespawn();

    void respawn();

    /** Cores do topo de um quadrado de {@code size} blocos a partir de (left, top); 0 onde não há nada. */
    void mapColors(int left, int top, int size, int[] out);

    /** Nome do pacote de recursos do jogador, ou "Padrão". */
    String resourcePack();

    /** Tempo do mundo em ticks; 0 corresponde às 6h. */
    long worldTime();

    /** Dificuldade de 0 (pacífico) a 3 (difícil). */
    int difficulty();

    /** Quantidade de entidades carregadas no mundo. */
    int entityCount();

    /** Velocidade de voo do jogador, ou -1 fora do criativo e do espectador. */
    float flySpeed();

    void flySpeed(float speed);

    boolean sprinting();

    /** Recarrega as texturas do jogo, como F3+T. */
    void reloadTextures();

    /** Verdadeiro com uma pérola do Ender na mão principal. */
    boolean holdingPearl();

    /** Quantas pérolas do Ender há no inventário. */
    int pearls();

    /** Item do jogo que ilustra o módulo no menu; um papel quando não há escolha. */
    Object moduleIcon(String module);

    /** A imagem do item do módulo, para quando o item ainda não pode ser criado (fora de um mundo). */
    default Picture moduleIconPicture(String module) {
        return null;
    }

    /** Uma pérola do Ender, para desenhar o ícone. */
    Object pearlStack();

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

    /** O código do Shift direito nesta versão, a tecla do menu de fábrica. */
    int rightShiftCode();

    /** Falso onde a versão do jogo ainda não tem o Old Animations. */
    default boolean hasOldAnimations() {
        return true;
    }

    /** Procura uma versão nova do client em segundo plano. @return o aviso a mostrar, vazio sem novidade */
    java.util.function.Supplier<String> startUpdate(java.util.function.BooleanSupplier enabled);

    /** Shift, Ctrl ou Alt pressionado, para o editor do HUD mover sem alinhar e escolher vários. */
    boolean shiftDown();

    boolean controlDown();

    boolean altDown();

    /** O UUID da conta em uso, com traços. */
    String accountId();

    /** De onde veio a conta em uso, para exibição. */
    String accountKind();

    /** O nome da conta que o launcher entregou. */
    String launcherName();

    boolean launcherAccount();

    /** Troca a conta em memória; vale na próxima entrada em um mundo ou servidor. */
    void useOffline(String name);

    void useMicrosoft(com.yinclient.account.MinecraftAccount account);

    void useLauncherAccount();

    /** Abre uma tela do client. */
    void open(View view);

    /** Volta a mostrar uma tela do próprio jogo, guardada antes. */
    void show(Object screen);
}
