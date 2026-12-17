package com.yinclient.staff.common;

import java.io.BufferedInputStream;
import java.io.ByteArrayOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * O mínimo de WebSocket (RFC 6455) para passar por hospedagens que só publicam sites: mensagens
 * de texto, fragmentos, ping e encerramento. Sem extensões e sem compressão.
 */
public final class WebSocket implements Channel {

    private static final String GUID = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final int HEAD_LIMIT = 8192;
    private static final long HEAD_MILLIS = 15000;
    private static final int CONTROL_LIMIT = 125;
    private static final int CONTINUATION = 0;
    private static final int TEXT = 1;
    private static final int CLOSE = 8;
    private static final int PING = 9;
    private static final int PONG = 10;

    private final InputStream in;
    private final OutputStream out;
    /** Quem inicia a conexão mascara o que envia; quem atende exige a máscara. */
    private final boolean client;
    private final SecureRandom random = new SecureRandom();

    private WebSocket(InputStream in, OutputStream out, boolean client) {
        this.in = in;
        this.out = out;
        this.client = client;
    }

    /** Pede a troca de protocolo em uma conexão já aberta. */
    public static WebSocket connect(Socket socket, String host) throws IOException {
        return connect(socket, host, "/");
    }

    /** Igual, num caminho do endereço (ex.: o gateway do Discord). */
    public static WebSocket connect(Socket socket, String host, String path) throws IOException {
        byte[] nonce = new byte[16];
        new SecureRandom().nextBytes(nonce);
        String key = Base64.getEncoder().encodeToString(nonce);
        OutputStream out = socket.getOutputStream();
        out.write(("GET " + path + " HTTP/1.1\r\nHost: " + host + "\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Key: " + key + "\r\nSec-WebSocket-Version: 13\r\n"
                + "User-Agent: YinClient\r\n\r\n").getBytes(Wire.UTF_8));
        out.flush();
        InputStream in = new BufferedInputStream(socket.getInputStream());
        Map<String, String> head = readHead(in);
        String status = head.get("");
        if (!status.startsWith("HTTP/1.1 101") || !accept(key).equals(head.get("sec-websocket-accept"))) {
            throw new IOException("O endereço não respondeu como o servidor do client: " + status);
        }
        return new WebSocket(in, out, true);
    }

    /** Um pedido recebido, antes de se decidir o que responder. */
    public static final class Request {
        /** Cabeçalhos com o nome em minúsculas; a primeira linha fica na chave vazia. */
        public final Map<String, String> headers;
        private final InputStream in;
        private final OutputStream out;

        private Request(Map<String, String> headers, InputStream in, OutputStream out) {
            this.headers = headers;
            this.in = in;
            this.out = out;
        }

        public boolean isUpgrade() {
            String upgrade = headers.get("upgrade");
            // Navegadores mandam Origin: o client não, e uma página não tem o que fazer aqui.
            return upgrade != null && upgrade.equalsIgnoreCase("websocket")
                    && headers.containsKey("sec-websocket-key") && !headers.containsKey("origin");
        }

        /** Responde como um site comum, para a hospedagem ver que o programa está de pé. */
        public void answerPage() throws IOException {
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: text/plain; charset=utf-8\r\nContent-Length: 10\r\n"
                    + "Connection: close\r\n\r\nYin Client").getBytes(Wire.UTF_8));
            out.flush();
        }

        /** Verdadeiro quando o pedido é {@code GET /status}, a contagem pública de jogadores. */
        public boolean isStatus() {
            String line = headers.get("");
            return line != null && (line.startsWith("GET /status ") || line.startsWith("GET /status?"));
        }

        /** Responde com JSON que qualquer site pode ler (só números, nada de nomes). */
        public void answerJson(String json) throws IOException {
            byte[] body = json.getBytes(Wire.UTF_8);
            out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: "
                    + body.length + "\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: public, max-age=30\r\n"
                    + "Connection: close\r\n\r\n").getBytes(Wire.UTF_8));
            out.write(body);
            out.flush();
        }

        public WebSocket upgrade() throws IOException {
            out.write(("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                    + "Sec-WebSocket-Accept: " + accept(headers.get("sec-websocket-key")) + "\r\n\r\n")
                    .getBytes(Wire.UTF_8));
            out.flush();
            return new WebSocket(in, out, false);
        }
    }

    public static Request receive(Socket socket) throws IOException {
        InputStream in = new BufferedInputStream(socket.getInputStream());
        return new Request(readHead(in), in, socket.getOutputStream());
    }

    @Override
    public String read(int limit) throws IOException {
        ByteArrayOutputStream message = new ByteArrayOutputStream();
        boolean started = false;
        while (true) {
            int first = in.read();
            if (first < 0) {
                return null;
            }
            int second = next();
            boolean last = (first & 0x80) != 0;
            int opcode = first & 0x0F;
            boolean masked = (second & 0x80) != 0;
            if ((first & 0x70) != 0 || masked == client) {
                throw new IOException("Quadro fora do protocolo");
            }
            long length = second & 0x7F;
            if (length >= 126) {
                int bytes = length == 126 ? 2 : 8;
                length = 0;
                for (int i = 0; i < bytes; i++) {
                    length = length << 8 | next();
                }
            }
            boolean control = opcode >= CLOSE;
            if (length < 0 || control && (!last || length > CONTROL_LIMIT)
                    || !control && length > limit - message.size()) {
                throw new IOException("Mensagem longa demais");
            }
            byte[] mask = masked ? exactly(4) : null;
            byte[] payload = exactly((int) length);
            if (mask != null) {
                for (int i = 0; i < payload.length; i++) {
                    payload[i] ^= mask[i & 3];
                }
            }
            if (opcode == CLOSE) {
                return null;
            } else if (opcode == PING) {
                frame(PONG, payload);
            } else if (opcode == TEXT && !started || opcode == CONTINUATION && started) {
                // Fragmentos vazios no meio não avançam a mensagem e permitiriam um laço sem fim.
                if (payload.length == 0 && started && !last) {
                    throw new IOException("Fragmento vazio");
                }
                message.write(payload);
                started = true;
                if (last) {
                    return new String(message.toByteArray(), Wire.UTF_8);
                }
            } else if (opcode != PONG) {
                throw new IOException("Quadro inesperado");
            }
        }
    }

    @Override
    public void write(String message) throws IOException {
        frame(TEXT, message.getBytes(Wire.UTF_8));
    }

    private synchronized void frame(int opcode, byte[] payload) throws IOException {
        ByteArrayOutputStream frame = new ByteArrayOutputStream(payload.length + 14);
        frame.write(0x80 | opcode);
        int mask = client ? 0x80 : 0;
        if (payload.length < 126) {
            frame.write(mask | payload.length);
        } else if (payload.length < 65536) {
            frame.write(mask | 126);
            frame.write(payload.length >>> 8);
            frame.write(payload.length);
        } else {
            frame.write(mask | 127);
            for (int shift = 56; shift >= 0; shift -= 8) {
                frame.write((int) ((long) payload.length >>> shift));
            }
        }
        if (client) {
            byte[] key = new byte[4];
            random.nextBytes(key);
            frame.write(key);
            for (int i = 0; i < payload.length; i++) {
                frame.write(payload[i] ^ key[i & 3]);
            }
        } else {
            frame.write(payload);
        }
        out.write(frame.toByteArray());
        out.flush();
    }

    private int next() throws IOException {
        int value = in.read();
        if (value < 0) {
            throw new EOFException();
        }
        return value;
    }

    private byte[] exactly(int length) throws IOException {
        byte[] result = new byte[length];
        for (int done = 0; done < length; ) {
            int read = in.read(result, done, length - done);
            if (read < 0) {
                throw new EOFException();
            }
            done += read;
        }
        return result;
    }

    /** Lê o cabeçalho HTTP com limite de tamanho e de tempo. */
    private static Map<String, String> readHead(InputStream in) throws IOException {
        Map<String, String> headers = new LinkedHashMap<String, String>();
        StringBuilder line = new StringBuilder();
        long start = System.nanoTime();
        for (int size = 0; size < HEAD_LIMIT; size++) {
            int c = in.read();
            if (c < 0 || (System.nanoTime() - start) / 1000000 > HEAD_MILLIS) {
                break;
            }
            if (c == '\n') {
                if (line.length() == 0) {
                    if (headers.containsKey("")) {
                        return headers;
                    }
                    break;
                }
                int colon = line.indexOf(":");
                if (!headers.containsKey("")) {
                    headers.put("", line.toString());
                } else if (colon > 0) {
                    String name = line.substring(0, colon).trim().toLowerCase(Locale.ROOT);
                    String value = line.substring(colon + 1).trim();
                    // Cabeçalhos repetidos formam uma lista.
                    String before = headers.get(name);
                    headers.put(name, before == null ? value : before + ", " + value);
                }
                line.setLength(0);
            } else if (c != '\r') {
                line.append((char) c);
            }
        }
        throw new IOException("Cabeçalho inválido");
    }

    private static String accept(String key) {
        try {
            return Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-1").digest((key + GUID).getBytes(Wire.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
