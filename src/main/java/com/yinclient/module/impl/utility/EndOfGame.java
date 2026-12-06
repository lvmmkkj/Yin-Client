package com.yinclient.module.impl.utility;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reconhece avisos de fim de partida no chat, ignorando falas de jogadores. */
public final class EndOfGame {

    /** Cargo entre colchetes, nome e um símbolo separador, qualquer que seja o servidor. */
    private static final Pattern RANKED_SPEECH =
            Pattern.compile("^\\s*(\\[[^\\]]*\\]\\s*)+[a-z0-9_]{3,16}\\s*[^a-z0-9_\\s]");

    private EndOfGame() {
    }

    /** @param triggers palavras ou frases separadas por ponto e vírgula. */
    public static boolean matches(String line, String triggers) {
        String text = line.toLowerCase(Locale.ROOT);
        if (RANKED_SPEECH.matcher(text).find()) {
            return false;
        }
        for (String trigger : triggers.toLowerCase(Locale.ROOT).split(";")) {
            String wanted = trigger.trim();
            if (wanted.isEmpty()) {
                continue;
            }
            // Palavra inteira (com plural simples), para um nome como "Darwin" não valer por "win".
            Matcher found = Pattern.compile("(?<![\\p{L}\\p{N}_])" + Pattern.quote(wanted)
                    + "s?(?![\\p{L}\\p{N}_])").matcher(text);
            if (!found.find()) {
                continue;
            }
            // "Nome: texto" e "<Nome> texto" são mensagens de jogadores.
            String before = text.substring(0, found.start());
            if (before.indexOf(':') < 0 && before.indexOf('<') < 0) {
                return true;
            }
        }
        return false;
    }
}
