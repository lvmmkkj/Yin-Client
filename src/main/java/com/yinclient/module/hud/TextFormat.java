package com.yinclient.module.hud;

/** Montagem dos textos de HUD editáveis pelo jogador. */
public final class TextFormat {

    public static final String STANDARD = "Padrão";
    public static final String BRACKETS = "[Rótulo] valor";
    public static final String COLON = "Rótulo: valor";
    public static final String VALUE = "Só valor";

    private static final String CODES = "0123456789abcdefklmnor";

    private TextFormat() {
    }

    /** @param standard o texto original do elemento, usado no formato padrão. */
    public static String apply(String mode, String title, String value, String standard) {
        if (VALUE.equals(mode)) {
            return value;
        }
        if (title.isEmpty()) {
            return STANDARD.equals(mode) ? standard : value;
        }
        if (BRACKETS.equals(mode)) {
            return "[" + title + "] " + value;
        }
        return COLON.equals(mode) ? title + ": " + value : standard;
    }

    /** Marca onde o dado entra num texto escrito pelo jogador. */
    public static final String PLACEHOLDER = "{valor}";

    /**
     * Como {@link #apply}, mas respeitando o que o jogador escreveu: um rótulo com
     * {@code {valor}} vale como texto completo, e um rótulo trocado aparece mesmo nos
     * elementos que, no formato padrão, mostram só o dado.
     */
    public static String compose(String mode, String title, boolean renamed, String value, String standard) {
        if (title.contains(PLACEHOLDER)) {
            return title.replace(PLACEHOLDER, value);
        }
        if (renamed && STANDARD.equals(mode) && !title.isEmpty() && !standard.contains(title)) {
            return title + " " + value;
        }
        return apply(mode, title, value, standard);
    }

    /** Uma linha formada por um texto do jogador e um dado. */
    public static String line(String prefix, String value) {
        String text = colorize(prefix);
        if (text.contains(PLACEHOLDER)) {
            return text.replace(PLACEHOLDER, value);
        }
        return text.isEmpty() ? value : text + " " + value;
    }

    /** Troca códigos como {@code &a} pelos códigos de cor do jogo. */
    public static String colorize(String text) {
        StringBuilder result = new StringBuilder(text);
        for (int i = 0; i + 1 < result.length(); i++) {
            if (result.charAt(i) == '&' && CODES.indexOf(Character.toLowerCase(result.charAt(i + 1))) >= 0) {
                result.setCharAt(i, '\u00a7');
            }
        }
        return result.toString();
    }
}
