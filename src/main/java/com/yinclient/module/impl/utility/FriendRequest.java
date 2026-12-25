package com.yinclient.module.impl.utility;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** O aviso de pedido de amizade do Hypixel; a linha inteira, para uma fala no chat não valer. */
public final class FriendRequest {

    private static final Pattern LINE =
            Pattern.compile("^Friend request from (?:\\[[^\\]]{1,12}\\] )?([A-Za-z0-9_]{1,16})$");

    private FriendRequest() {
    }

    /** @return o nome de quem pediu, ou {@code null}. */
    public static String sender(String line) {
        // O Hypixel pode mandar o aviso com os botões na mesma mensagem; jogador não digita quebra de linha.
        for (String part : line.split("\n")) {
            Matcher found = LINE.matcher(part.trim());
            if (found.matches()) {
                return found.group(1);
            }
        }
        return null;
    }
}
