package com.yinclient.moderno.core;

/** Botão clicável em uma linha do chat que só o próprio jogador vê. */
public final class ChatButton {

    public final String label;
    public final int color;
    /** Comando sem a barra, tratado pelo client sem sair do computador. */
    public final String command;
    public final String help;

    public ChatButton(String label, int color, String command, String help) {
        this.label = label;
        this.color = color;
        this.command = command;
        this.help = help;
    }
}
