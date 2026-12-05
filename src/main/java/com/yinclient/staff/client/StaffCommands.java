package com.yinclient.staff.client;

import java.util.Locale;

/**
 * Comandos de equipe digitados no chat do jogo. São tratados aqui e nunca chegam ao
 * servidor de jogo, ao histórico do chat nem ao preenchimento automático.
 */
public final class StaffCommands {

    public interface Actions {
        /** @param password vazio quando a senha deve ser pedida em uma tela com máscara. */
        void login(String password);

        void logout();

        void tag(String text);

        void server(String address);

        /** @param command o nome do comando de skin, sem a barra */
        void skin(String command, String argument);
    }

    private static final String[] COMMANDS = {"/loginstaff", "/logoutstaff", "/tagstaff", "/servidorstaff",
            "/skinver", "/skinocultar", "/skindenunciar", "/skinremover", "/skinbanir", "/skinliberar"};

    private StaffCommands() {
    }

    /** Verdadeiro para qualquer texto que comece como um comando de equipe, mesmo colado à senha. */
    public static boolean isPrivate(String message) {
        if (message == null) {
            return false;
        }
        String text = message.trim().toLowerCase(Locale.ROOT);
        for (String command : COMMANDS) {
            if (text.startsWith(command)) {
                return true;
            }
        }
        return false;
    }

    /** @return falso para mensagens que o jogo deve enviar normalmente. */
    public static boolean handle(String message, Actions actions) {
        if (!isPrivate(message)) {
            return false;
        }
        String text = message.trim();
        String lower = text.toLowerCase(Locale.ROOT);
        for (String command : COMMANDS) {
            if (lower.startsWith(command)) {
                String argument = text.substring(command.length()).trim();
                if (command.equals(COMMANDS[0])) {
                    actions.login(argument);
                } else if (command.equals(COMMANDS[1])) {
                    actions.logout();
                } else if (command.equals(COMMANDS[2])) {
                    actions.tag(argument);
                } else if (command.equals(COMMANDS[3])) {
                    actions.server(argument);
                } else {
                    actions.skin(command.substring(1), argument);
                }
                break;
            }
        }
        return true;
    }
}
