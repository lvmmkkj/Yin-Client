package com.yinclient.discord;

import java.io.DataInput;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.Charset;

/** Quadros do canal local do Discord: código e tamanho (4 bytes cada, little-endian) e o JSON. */
public final class DiscordFrames {

    public static final int HANDSHAKE = 0;
    public static final int FRAME = 1;
    public static final int CLOSE = 2;

    private static final int LIMIT = 65536;
    private static final Charset UTF_8 = Charset.forName("UTF-8");

    public static final class Frame {
        public final int code;
        public final String json;

        Frame(int code, String json) {
            this.code = code;
            this.json = json;
        }
    }

    private DiscordFrames() {
    }

    public static byte[] encode(int code, String json) {
        byte[] body = json.getBytes(UTF_8);
        return ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN)
                .putInt(code).putInt(body.length).put(body).array();
    }

    public static Frame read(DataInput in) throws IOException {
        byte[] header = new byte[8];
        in.readFully(header);
        ByteBuffer values = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
        int code = values.getInt();
        int length = values.getInt();
        if (length < 0 || length > LIMIT) {
            throw new IOException("Resposta inesperada do Discord");
        }
        byte[] body = new byte[length];
        in.readFully(body);
        return new Frame(code, new String(body, UTF_8));
    }
}
