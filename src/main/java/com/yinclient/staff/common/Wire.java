package com.yinclient.staff.common;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.Charset;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.regex.Pattern;

/** Formato das mensagens com o servidor de equipe: um objeto JSON por linha, com tamanho limitado. */
public final class Wire {

    public static final int DEFAULT_PORT = 25580;
    public static final Charset UTF_8 = Charset.forName("UTF-8");
    /** Limite de linha enviada por um cliente, para ninguém esgotar a memória do servidor. */
    public static final int CLIENT_LINE = 32768;
    /** Quantos nicks cabem em uma pergunta sobre skins. */
    public static final int NAMES_PER_QUERY = 100;
    /** Linhas do servidor podem trazer a lista de toda a equipe. */
    public static final int SERVER_LINE = 262144;
    public static final int TAG_LENGTH = 24;

    private static final int MAX_DEPTH = 8;
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final Pattern NONCE = Pattern.compile("[0-9a-f]{32}");

    private Wire() {
    }

    public static boolean validName(String name) {
        return name != null && NAME.matcher(name).matches();
    }

    public static boolean validNonce(String nonce) {
        return nonce != null && NONCE.matcher(nonce).matches();
    }

    /**
     * Identificador usado para provar à Mojang quem é o jogador. Mistura números sorteados
     * pelos dois lados e é calculado em cada um, então um servidor malicioso não consegue
     * fazê-lo coincidir com o de um servidor de jogo para se passar pelo jogador.
     */
    public static String proofId(String serverNonce, String clientNonce) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1")
                    .digest(("yin-equipe|" + serverNonce + "|" + clientNonce).getBytes(UTF_8));
            StringBuilder result = new StringBuilder();
            for (byte b : hash) {
                result.append(String.format("%02x", b & 0xFF));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Remove códigos de cor e caracteres de controle e limita o tamanho. */
    public static String clean(String text, int limit) {
        if (text == null) {
            return "";
        }
        StringBuilder result = new StringBuilder();
        for (int i = 0; i < text.length() && result.length() < limit; i++) {
            char c = text.charAt(i);
            if (c != '§' && !Character.isISOControl(c) && Character.getType(c) != Character.FORMAT) {
                result.append(c);
            }
        }
        return result.toString().trim();
    }

    /** @return a próxima linha, ou {@code null} no fim da conexão. */
    public static String readLine(Reader reader, int limit) throws IOException {
        StringBuilder line = new StringBuilder();
        while (true) {
            int c = reader.read();
            if (c < 0) {
                return null;
            }
            if (c == '\n') {
                return line.toString();
            }
            if (line.length() >= limit) {
                throw new IOException("Linha longa demais");
            }
            line.append((char) c);
        }
    }

    /** @return o objeto da linha, ou {@code null} se ela não for um objeto JSON. */
    public static JsonObject parse(String line) {
        if (tooDeep(line)) {
            return null;
        }
        try {
            JsonElement element = new JsonParser().parse(line);
            return element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        } catch (StackOverflowError e) {
            return null;
        }
    }

    /** Aninhamento profundo estouraria a pilha do leitor de JSON; o protocolo é raso. */
    private static boolean tooDeep(String line) {
        int depth = 0;
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (quoted) {
                if (c == '\\') {
                    i++;
                } else if (c == '"') {
                    quoted = false;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == '[' || c == '{') {
                if (++depth > MAX_DEPTH) {
                    return true;
                }
            } else if (c == ']' || c == '}') {
                depth--;
            }
        }
        return false;
    }

    public static String text(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() ? element.getAsString() : "";
    }

    public static JsonObject packet(String type) {
        JsonObject object = new JsonObject();
        object.addProperty("t", type);
        return object;
    }

    public static JsonObject packet(String type, String key, String value) {
        JsonObject object = packet(type);
        object.addProperty(key, value);
        return object;
    }
}
