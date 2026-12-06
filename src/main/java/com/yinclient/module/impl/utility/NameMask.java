package com.yinclient.module.impl.utility;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Substituição de nomes em um texto. */
public final class NameMask {

    private static final Pattern WORD = Pattern.compile("(?<![A-Za-z0-9_])[A-Za-z0-9_]{3,16}(?![A-Za-z0-9_])");
    private static final Pattern COLOR = Pattern.compile("\u00a7.");

    private NameMask() {
    }

    /** Devolve o mesmo objeto quando não há o que trocar. */
    public static String apply(String text, String name, String alias) {
        // Nomes muito curtos trocariam pedaços de palavras comuns.
        if (name == null || name.length() < 3 || alias.isEmpty() || !text.contains(name)) {
            return text;
        }
        return text.replace(name, alias);
    }

    /**
     * Troca palavras inteiras que sejam nomes conhecidos. Os códigos de cor separam palavras,
     * para um nome colado a uma cor também ser encontrado.
     */
    public static String words(String text, Map<String, String> aliases) {
        if (aliases.isEmpty() || text.length() < 3) {
            return text;
        }
        StringBuilder result = new StringBuilder();
        Matcher color = COLOR.matcher(text);
        int from = 0;
        boolean changed = false;
        while (true) {
            boolean found = color.find();
            String part = text.substring(from, found ? color.start() : text.length());
            String replaced = plain(part, aliases);
            changed |= replaced != part;
            result.append(replaced);
            if (!found) {
                return changed ? result.toString() : text;
            }
            result.append(color.group());
            from = color.end();
        }
    }

    private static String plain(String part, Map<String, String> aliases) {
        Matcher word = WORD.matcher(part);
        StringBuffer result = null;
        while (word.find()) {
            String alias = aliases.get(word.group());
            if (alias != null) {
                if (result == null) {
                    result = new StringBuffer();
                }
                word.appendReplacement(result, Matcher.quoteReplacement(alias));
            }
        }
        if (result == null) {
            return part;
        }
        word.appendTail(result);
        return result.toString();
    }
}
