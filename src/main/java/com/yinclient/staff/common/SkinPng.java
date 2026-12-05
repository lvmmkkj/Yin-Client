package com.yinclient.staff.common;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Iterator;
import java.util.regex.Pattern;

/** Uma skin que passa pela rede: nada é usado sem antes ser conferido e regravado. */
public final class SkinPng {

    /** Folga sobre o maior PNG de 64x64 sem compressão nenhuma. */
    public static final int MAX_BYTES = 20000;
    private static final Pattern HASH = Pattern.compile("[0-9a-f]{64}");

    private SkinPng() {
    }

    public static boolean validHash(String hash) {
        return hash != null && HASH.matcher(hash).matches();
    }

    /**
     * @return um PNG novo só com os pixels, sem nada que viesse junto no original, ou {@code null}
     * se os dados não forem uma skin de 64x64 ou 64x32
     */
    public static byte[] normalize(byte[] data) {
        if (data == null || data.length > 1024 * 1024) {
            return null;
        }
        try (ImageInputStream in = new MemoryCacheImageInputStream(new ByteArrayInputStream(data))) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(in);
            if (!readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                if (!"png".equalsIgnoreCase(reader.getFormatName())) {
                    return null;
                }
                reader.setInput(in);
                // As medidas são conferidas antes de abrir a imagem inteira.
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width != 64 || height != 64 && height != 32) {
                    return null;
                }
                BufferedImage source = reader.read(0);
                BufferedImage plain = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                plain.setRGB(0, 0, width, height, source.getRGB(0, 0, width, height, null, 0, width), 0, width);
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                if (!ImageIO.write(plain, "png", out) || out.size() > MAX_BYTES) {
                    return null;
                }
                return out.toByteArray();
            } finally {
                reader.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public static String hash(byte[] data) {
        try {
            StringBuilder result = new StringBuilder();
            for (byte b : MessageDigest.getInstance("SHA-256").digest(data)) {
                result.append(String.format("%02x", b & 0xFF));
            }
            return result.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
