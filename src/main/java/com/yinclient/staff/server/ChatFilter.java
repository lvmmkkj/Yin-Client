package com.yinclient.staff.server;

import com.yinclient.staff.common.ChatText;
import com.yinclient.staff.common.Wire;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Palavras proibidas ({@code chat-filtro.txt}) e domínios liberados ({@code chat-links.txt}), um
 * por linha, na pasta de dados. Sem os arquivos, valem as listas abaixo, gravadas na primeira
 * partida para a equipe editar.
 */
final class ChatFilter {

    private static final List<String> DEFAULT_WORDS = Arrays.asList(
            "puta", "caralho", "arrombado", "buceta", "fdp", "vsf", "pnc", "viado", "retardado", "corno",
            "fuck", "fucker", "cunt", "bitch", "retard", "faggot", "nigger", "nigga");
    private static final List<String> DEFAULT_LINKS = Arrays.asList(
            "youtube.com", "youtu.be", "twitch.tv", "github.com", "lvmmkkj.github.io", "imgur.com");
    /** Só endereços com protocolo, {@code www.} ou um final conhecido contam como link. */
    private static final Pattern LINK = Pattern.compile(
            "(?i)(?:https?://|www\\.)?((?:[a-z0-9-]{1,63}\\.)+(?:com|net|org|gg|io|br|xyz|me|tv|ly|co|dev|app|ru|info|link|site|online|store|club|be|us|uk|cc|tk|ml|ga|cf|gq|pw|top|live|fun|shop|gl))(?![a-z0-9-])(?:/\\S*)?");

    private final Set<String> words = new HashSet<String>();
    private final Set<String> links = new HashSet<String>();
    /** As mesmas palavras sem letras repetidas. */
    private final Set<String> squeezed = new HashSet<String>();

    ChatFilter(File directory) throws IOException {
        load(directory.toPath().resolve("chat-filtro.txt"), DEFAULT_WORDS, words);
        load(directory.toPath().resolve("chat-links.txt"), DEFAULT_LINKS, links);
        for (String word : words) {
            squeezed.add(squeeze(word));
        }
    }

    /** Verdadeiro se alguma palavra, mesmo disfarçada com números ou letras repetidas, é proibida. */
    boolean offensive(String text) {
        String folded = ChatText.fold(ChatText.visible(text))
                .replace('0', 'o').replace('1', 'i').replace('3', 'e').replace('4', 'a')
                .replace('5', 's').replace('7', 't').replace('@', 'a').replace('$', 's');
        String[] tokens = folded.split("[^a-z]+");
        StringBuilder joined = new StringBuilder();
        for (String token : tokens) {
            if (token.isEmpty()) {
                continue;
            }
            if (words.contains(token) || squeezed.contains(squeeze(token))) {
                return true;
            }
            joined.append(token.length() == 1 ? token : " ");
        }
        // "p u t a": letras soltas juntadas.
        for (String piece : joined.toString().split(" ")) {
            if (piece.length() > 2 && (words.contains(piece) || squeezed.contains(squeeze(piece)))) {
                return true;
            }
        }
        return false;
    }

    /** @return o primeiro domínio fora da lista liberada, ou {@code null} */
    String blockedLink(String text) {
        Matcher matcher = LINK.matcher(ChatText.visible(text));
        while (matcher.find()) {
            String domain = matcher.group(1).toLowerCase(Locale.ROOT);
            if (!allowed(domain)) {
                return domain;
            }
        }
        return null;
    }

    private boolean allowed(String domain) {
        for (String allowed : links) {
            if (domain.equals(allowed) || domain.endsWith("." + allowed)) {
                return true;
            }
        }
        return false;
    }

    /** "putaaa" vira "puta". */
    private static String squeeze(String token) {
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < token.length(); i++) {
            if (i == 0 || token.charAt(i) != token.charAt(i - 1)) {
                result.append(token.charAt(i));
            }
        }
        return result.toString();
    }

    private static void load(Path file, List<String> defaults, Set<String> into) throws IOException {
        if (!Files.exists(file)) {
            Files.write(file, (String.join("\n", defaults) + "\n").getBytes(Wire.UTF_8));
        }
        for (String line : new String(Files.readAllBytes(file), Wire.UTF_8).split("\n")) {
            String entry = ChatText.fold(line.trim());
            if (!entry.isEmpty() && !entry.startsWith("#")) {
                into.add(entry);
            }
        }
    }
}
