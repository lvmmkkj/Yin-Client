package com.yinclient.staff.client;

import com.yinclient.staff.common.Role;

import java.util.ArrayList;
import java.util.List;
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

        void help();
    }

    /** Mostra os comandos; não é secreto, então fica fora de {@link #isPrivate}. */
    private static final String HELP = "/yin";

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

    /** Só a palavra exata, para não engolir comandos de servidores que comecem igual. */
    private static boolean isHelp(String message) {
        if (message == null) {
            return false;
        }
        String text = message.trim().toLowerCase(Locale.ROOT);
        return text.equals(HELP) || text.startsWith(HELP + " ");
    }

    /**
     * Os comandos que a pessoa pode usar agora.
     *
     * @param active o cargo com que ela entrou na equipe; {@link Role#MEMBRO} sem entrada, caso em
     *               que nada sobre a equipe é mencionado
     */
    public static List<String> help(Role active) {
        List<String> lines = new ArrayList<String>();
        lines.add("\u00a79\u00a7lYin Client\u00a7r \u00a77- comandos");
        lines.add(line("/yin", "mostra esta lista"));
        lines.add(line("/skinver", "liga ou desliga as skins dos outros"));
        lines.add(line("/skinocultar <nick>", "esconde ou mostra a skin de alguém"));
        lines.add(line("/skindenunciar <nick>", "esconde a skin e avisa a equipe"));
        lines.add(line("Abas do chat", "Yin Global e Staff, em cima do chat; /ajuda dentro delas"));
        if (!active.isStaff()) {
            return lines;
        }
        lines.add("\u00a77Equipe " + active.tag("") + "\u00a77:");
        lines.add(line("/logoutstaff", "sai da equipe neste computador"));
        lines.add(line("/tagstaff <texto>", "texto ao lado da etiqueta, cores com &"));
        if (active.compareTo(Role.MODERADOR) >= 0) {
            lines.add(line("/skinremover <nick>", "remove a skin compartilhada"));
            lines.add(line("/skinbanir <nick>", "remove e bloqueia"));
            lines.add(line("/skinliberar <nick>", "desbloqueia e solta o nick"));
        }
        return lines;
    }

    private static String line(String command, String text) {
        return "\u00a7e" + command + " \u00a77- " + text;
    }

    /** @return falso para mensagens que o jogo deve enviar normalmente. */
    public static boolean handle(String message, Actions actions) {
        if (isHelp(message)) {
            actions.help();
            return true;
        }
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
