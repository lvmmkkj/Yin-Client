package com.yinclient.moderno.core;

/** A lista de servidores do próprio jogo (servers.dat), com ping. */
public interface Servers {

    int size();

    String name(int index);

    String address(int index);

    /** Mensagem do servidor, ou o motivo de não responder. */
    String motd(int index);

    String players(int index);

    /** Milissegundos; negativo enquanto não há resposta. */
    long ping(int index);

    void add(String name, String address);

    void remove(int index);

    void refresh();

    /** A cada quadro, para as respostas chegarem. */
    void poll();

    void connect(int index);

    /** Cancela os pings; chamado ao sair da tela. */
    void close();
}
