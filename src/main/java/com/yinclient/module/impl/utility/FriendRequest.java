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
        Matcher found = LINE.matcher(line.trim());
        return found.matches() ? found.group(1) : null;
    }
}
