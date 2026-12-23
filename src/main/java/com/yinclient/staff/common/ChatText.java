package com.yinclient.staff.common;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Regras de texto do chat global, iguais no servidor e no client: canais, limpeza, códigos de
 * cor ({@code &a}, {@code &l}, {@code #FF5733}) e durações.
 */
public final class ChatText {

    public static final String STAFF = "staff";
    /** Canais na ordem da lista; o de equipe é o último. */
    public static final String[] CHANNELS = {"global", STAFF};
    /** Caracteres visíveis por mensagem, sem contar os códigos de cor. */
    public static final int MAX_VISIBLE = 100;
    /** Tamanho com os códigos, para ninguém mandar uma parede de cores. */
    public static final int MAX_RAW = 300;
    /** Marca de cor hexadecimal no texto já convertido: {@code §#RRGGBB}. */
    public static final char HEX_MARK = '#';

    /** {@code &} seguido de cor ou estilo; o embaralhado ({@code &k}) fica de fora. */
    private static final Pattern CODE = Pattern.compile("&([0-9a-fA-FlmnorLMNOR])");
    private static final Pattern HEX = Pattern.compile("&?#([0-9a-fA-F]{6})");
    private static final Pattern TAG = Pattern.compile("<[^<>]{0,200}>");
    private static final Pattern DURATION = Pattern.compile("(\\d{1,6})\\s*([smhdw]?)");

    private ChatText() {
    }

    /** O canal pelo nome digitado, com ou sem acento e {@code #}; {@code null} se não existe. */
    public static String channel(String name) {
        if (name == null) {
            return null;
        }
        String key = fold(name.trim()).replace("#", "");
        if (key.equals("english") || key.equals("en")) {
            key = "ingles";
        } else if (key.equals("pt") || key.equals("br")) {
            key = key.equals("br") ? "brasil" : "portugues";
        }
        for (String channel : CHANNELS) {
            if (channel.equals(key)) {
                return channel;
            }
        }
        return null;
    }

    /** Nome para mostrar, com acento. */
    public static String label(String channel) {
        if ("ingles".equals(channel)) {
            return "inglês";
        }
        if ("portugues".equals(channel)) {
            return "português";
        }
        return channel;
    }

    public static String publicChannels() {
        StringBuilder result = new StringBuilder();
        for (String channel : CHANNELS) {
            if (!STAFF.equals(channel)) {
                result.append(result.length() == 0 ? "" : ", ").append(label(channel));
            }
        }
        return result.toString();
    }

    /** Sem caracteres de controle, sem tags HTML e sem espaços repetidos; códigos {@code &} continuam. */
    public static String sanitize(String text) {
        String clean = Wire.clean(text, MAX_RAW + 50);
        clean = TAG.matcher(clean).replaceAll("");
        return clean.replaceAll("\\s+", " ").trim();
    }

    /** Só o texto que aparece, sem códigos de cor. */
    public static String visible(String text) {
        return HEX.matcher(CODE.matcher(text == null ? "" : text).replaceAll("")).replaceAll("");
    }

    /** Texto simples e limitado, para motivos e nomes. */
    public static String plain(String text, int limit) {
        String result = visible(sanitize(text));
        return result.length() > limit ? result.substring(0, limit) : result;
    }

    /**
     * Troca {@code &a} por {@code §a} e {@code #FF5733} por {@code §#FF5733}. Cada edição do jogo
     * desenha a marca hexadecimal do seu jeito (a 1.8.9 usa a cor mais próxima).
     */
    public static String toLegacy(String text) {
        Matcher hex = HEX.matcher(text);
        StringBuffer result = new StringBuffer();
        while (hex.find()) {
            hex.appendReplacement(result, Matcher.quoteReplacement("§" + HEX_MARK + hex.group(1).toUpperCase(Locale.ROOT)));
        }
        hex.appendTail(result);
        Matcher code = CODE.matcher(result.toString());
        StringBuffer done = new StringBuffer();
        while (code.find()) {
            code.appendReplacement(done, Matcher.quoteReplacement("§" + code.group(1).toLowerCase(Locale.ROOT)));
        }
        code.appendTail(done);
        return done.toString();
    }

    /** As 16 cores do jogo, na ordem dos códigos 0 a f. */
    private static final int[] LEGACY = {0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00,
            0xAAAAAA, 0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF};

    /** Código de cor do jogo mais próximo do RGB dado. */
    public static char nearestLegacy(int rgb) {
        int best = 15;
        long bestDistance = Long.MAX_VALUE;
        for (int i = 0; i < LEGACY.length; i++) {
            long dr = ((rgb >> 16) & 0xFF) - ((LEGACY[i] >> 16) & 0xFF);
            long dg = ((rgb >> 8) & 0xFF) - ((LEGACY[i] >> 8) & 0xFF);
            long db = (rgb & 0xFF) - (LEGACY[i] & 0xFF);
            long distance = dr * dr * 3 + dg * dg * 4 + db * db * 2;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        return "0123456789abcdef".charAt(best);
    }

    /** Converte as marcas {@code §#RRGGBB} na cor do jogo mais próxima, para a 1.8.9. */
    public static String legacyOnly(String text) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '§' && i + 8 <= text.length() && text.charAt(i + 1) == HEX_MARK) {
                try {
                    int rgb = Integer.parseInt(text.substring(i + 2, i + 8), 16);
                    result.append('§').append(nearestLegacy(rgb));
                    i += 7;
                    continue;
                } catch (NumberFormatException e) {
                    // Segue como texto.
                }
            }
            result.append(c);
        }
        return result.toString();
    }

    /** Duração em milissegundos: {@code 30s}, {@code 10m}, {@code 2h}, {@code 1d}, {@code 1w}; número sozinho é minuto. Zero se inválida. */
    public static long parseDuration(String text) {
        Matcher matcher = DURATION.matcher(text == null ? "" : text.trim().toLowerCase(Locale.ROOT));
        if (!matcher.matches()) {
            return 0;
        }
        long amount = Long.parseLong(matcher.group(1));
        String unit = matcher.group(2);
        long millis = unit.equals("s") ? 1000L : unit.equals("h") ? 3600000L : unit.equals("d") ? 86400000L
                : unit.equals("w") ? 604800000L : 60000L;
        long result = amount * millis;
        // Silêncio máximo de 30 dias; para mais, banimento.
        return result <= 0 ? 0 : Math.min(result, 30L * 86400000L);
    }

    public static String duration(long millis) {
        long seconds = Math.max(1, (millis + 999) / 1000);
        if (seconds < 60) {
            return seconds + "s";
        }
        long minutes = (seconds + 59) / 60;
        if (minutes < 60) {
            return minutes + "min";
        }
        long hours = minutes / 60;
        if (hours < 48) {
            return hours + "h" + (minutes % 60 == 0 ? "" : " " + minutes % 60 + "min");
        }
        return hours / 24 + " dias";
    }

    /** Minúsculas sem acento. */
    public static String fold(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    /** Verdadeiro se a mensagem tem uma das palavras separadas por vírgula, sem diferenciar maiúsculas. */
    public static boolean matches(String words, String message) {
        String lower = message.toLowerCase(java.util.Locale.ROOT);
        for (String word : words.toLowerCase(java.util.Locale.ROOT).split(",")) {
            if (!word.trim().isEmpty() && lower.contains(word.trim())) {
                return true;
            }
        }
        return false;
    }
}
