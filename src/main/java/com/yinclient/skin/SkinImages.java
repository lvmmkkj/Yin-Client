package com.yinclient.skin;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** Os arquivos de skin da pasta: quais servem e que formato de braço têm. */
public final class SkinImages {

    private static final long MAX_BYTES = 1024 * 1024;
    private static final int MAX_FILES = 60;
    private static final int MAX_NAME = 32;
    private static final String WRONG = "Use um PNG de skin, com 64x64 ou 64x32 pixels.";

    private SkinImages() {
    }

    /** Só nomes simples de PNG: o nome vem de um arquivo que pode ter sido editado. */
    public static boolean isSkinName(String name) {
        return name != null && name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf(':') < 0
                && name.toLowerCase(Locale.ROOT).endsWith(".png");
    }

    /**
     * Copia para a pasta o PNG escolhido, sem alterar o original nem sobrescrever outro.
     *
     * @return o nome do arquivo criado
     * @throws IllegalArgumentException com o motivo, se o arquivo não servir
     */
    static String add(File folder, File source) throws IOException {
        BufferedImage image = null;
        if (isSkinName(source.getName())) {
            try {
                image = read(source);
            } catch (IOException | RuntimeException e) {
                image = null;
            }
        }
        if (image == null) {
            throw new IllegalArgumentException(WRONG);
        }
        if (list(folder).size() >= MAX_FILES) {
            throw new IllegalArgumentException("A pasta já tem " + MAX_FILES + " skins. Apague alguma.");
        }
        String original = source.getName().substring(0, source.getName().length() - 4);
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < original.length() && clean.length() < MAX_NAME; i++) {
            char c = original.charAt(i);
            clean.append(Character.isLetterOrDigit(c) || c == '-' || c == ' ' ? c : '_');
        }
        String base = clean.toString().trim().isEmpty() ? "skin" : clean.toString().trim();
        File target = new File(folder, base + ".png");
        for (int i = 2; target.exists(); i++) {
            target = new File(folder, base + " " + i + ".png");
        }
        Files.copy(source.toPath(), target.toPath());
        return target.getName();
    }

    static List<String> list(File folder) {
        List<String> result = new ArrayList<String>();
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && isSkinName(file.getName()) && file.length() <= MAX_BYTES) {
                    result.add(file.getName());
                }
            }
        }
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result.size() > MAX_FILES ? new ArrayList<String>(result.subList(0, MAX_FILES)) : result;
    }

    /** @return a skin, ou {@code null} se o arquivo não for uma imagem de 64x64 ou 64x32 */
    static BufferedImage read(File file) throws IOException {
        if (!file.isFile() || file.length() > MAX_BYTES) {
            return null;
        }
        try (ImageInputStream in = ImageIO.createImageInputStream(file)) {
            Iterator<ImageReader> readers = in == null ? null : ImageIO.getImageReaders(in);
            if (readers == null || !readers.hasNext()) {
                return null;
            }
            ImageReader reader = readers.next();
            try {
                reader.setInput(in);
                // As medidas são conferidas antes de abrir a imagem inteira na memória.
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width != 64 || height != 64 && height != 32) {
                    return null;
                }
                return reader.read(0);
            } finally {
                reader.dispose();
            }
        }
    }

    /** Skins de braço fino deixam vazia a coluna que só o braço largo usa. */
    static boolean looksThin(BufferedImage skin) {
        return skin.getHeight() == 64 && skin.getColorModel().hasAlpha()
                && skin.getRGB(54, 20) >>> 24 == 0 && skin.getRGB(55, 31) >>> 24 == 0;
    }
}
