package com.yinclient.module.impl.visual.cosmetics;

import org.apache.logging.log4j.LogManager;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * As imagens de capa do usuário, nas versões novas: o arquivo é lido aqui, recortado no formato da capa
 * e reduzido a uma grade de cores. Nada é enviado a lugar nenhum.
 */
public final class CapeFiles {

    public static final int COLUMNS = 20;
    public static final int ROWS = 32;
    private static final int WIDTH = 160;
    private static final int HEIGHT = 256;
    private static final long MAX_BYTES = 20 * 1024 * 1024;
    private static final int MAX_SIDE = 12000;
    private static final int MAX_NAME = 32;
    private static final int MAX_FILES = 40;
    private static final long REFRESH_MILLIS = 2000;

    private final File folder;
    private final Map<String, Entry> loaded = new HashMap<>();
    private List<String> names = Collections.emptyList();
    private long nextAt;

    public CapeFiles(File folder) {
        this.folder = folder;
    }

    public File folder() {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            LogManager.getLogger("YinClient").warn("Não foi possível criar a pasta de capas");
        }
        return folder;
    }

    /** Os arquivos da pasta, em ordem alfabética; relidos a cada poucos segundos. */
    public List<String> names() {
        long now = System.currentTimeMillis();
        if (now >= nextAt) {
            nextAt = now + REFRESH_MILLIS;
            names = list(folder);
        }
        return names;
    }

    /**
     * Guarda na pasta uma cópia da imagem, já no formato da capa; o original não é alterado.
     *
     * @return o nome do arquivo criado
     * @throws IllegalArgumentException com o motivo, se a imagem não puder ser usada
     */
    public String add(File source) throws IOException {
        if (!source.isFile()) {
            throw new IllegalArgumentException("Arquivo não encontrado.");
        }
        if (source.length() > MAX_BYTES) {
            throw new IllegalArgumentException("A imagem passa de 20 MB.");
        }
        BufferedImage image;
        try {
            image = read(source);
        } catch (IOException | RuntimeException e) {
            image = null;
        }
        if (image == null) {
            throw new IllegalArgumentException("Não deu para ler a imagem. Use PNG ou JPG.");
        }
        if (list(folder()).size() >= MAX_FILES) {
            throw new IllegalArgumentException("A pasta já tem " + MAX_FILES + " imagens. Apague alguma.");
        }
        File target = freeFile(folder(), baseName(source.getName()));
        if (!ImageIO.write(image, "png", target)) {
            throw new IOException("Sem gravador de PNG");
        }
        nextAt = 0;
        return target.getName();
    }

    static String baseName(String fileName) {
        int dot = fileName.lastIndexOf('.');
        String base = dot > 0 ? fileName.substring(0, dot) : fileName;
        StringBuilder clean = new StringBuilder();
        for (int i = 0; i < base.length() && clean.length() < MAX_NAME; i++) {
            char c = base.charAt(i);
            clean.append(Character.isLetterOrDigit(c) || c == '-' || c == ' ' ? c : '_');
        }
        String result = clean.toString().trim();
        return result.isEmpty() ? "capa" : result;
    }

    static File freeFile(File folder, String base) {
        File file = new File(folder, base + ".png");
        for (int i = 2; file.exists(); i++) {
            file = new File(folder, base + " " + i + ".png");
        }
        return file;
    }

    static List<String> list(File folder) {
        List<String> result = new ArrayList<>();
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && isImageName(file.getName()) && file.length() <= MAX_BYTES) {
                    result.add(file.getName());
                }
            }
        }
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result.size() > MAX_FILES ? new ArrayList<>(result.subList(0, MAX_FILES)) : result;
    }

    /** Só nomes simples de PNG ou JPG: o nome vem do perfil, que pode ter sido editado. */
    static boolean isImageName(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf(':') < 0
                && (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg"));
    }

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
                int width = reader.getWidth(0);
                int height = reader.getHeight(0);
                if (width > MAX_SIDE || height > MAX_SIDE) {
                    return null;
                }
                int step = Math.max(1, Math.min(width / (2 * WIDTH), height / (2 * HEIGHT)));
                ImageReadParam part = reader.getDefaultReadParam();
                part.setSourceSubsampling(step, step, 0, 0);
                return fit(reader.read(0, part));
            } finally {
                reader.dispose();
            }
        }
    }

    /** Preenche a capa inteira, cortando o que sobra nas bordas. */
    static BufferedImage fit(BufferedImage source) {
        double scale = Math.max(WIDTH / (double) source.getWidth(), HEIGHT / (double) source.getHeight());
        int width = (int) Math.ceil(source.getWidth() * scale);
        int height = (int) Math.ceil(source.getHeight() * scale);
        BufferedImage result = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        graphics.drawImage(source, (WIDTH - width) / 2, (HEIGHT - height) / 2, width, height, null);
        graphics.dispose();
        return result;
    }

    /** A cor média de cada célula da capa, linha por linha, ou {@code null} se o arquivo não servir. */
    public int[] cells(String name) {
        if (name.isEmpty() || !isImageName(name)) {
            return null;
        }
        long now = System.currentTimeMillis();
        Entry entry = loaded.get(name);
        if (entry != null && now < entry.checkAt) {
            return entry.cells;
        }
        File file = new File(folder, name);
        long stamp = file.lastModified();
        if (entry == null || entry.stamp != stamp) {
            entry = new Entry(stamp, sample(file));
            loaded.put(name, entry);
        }
        entry.checkAt = now + REFRESH_MILLIS;
        return entry.cells;
    }

    private static int[] sample(File file) {
        try {
            BufferedImage image = read(file);
            if (image == null) {
                return null;
            }
            int[] cells = new int[COLUMNS * ROWS];
            int w = WIDTH / COLUMNS;
            int h = HEIGHT / ROWS;
            for (int row = 0; row < ROWS; row++) {
                for (int column = 0; column < COLUMNS; column++) {
                    long a = 0;
                    long r = 0;
                    long g = 0;
                    long b = 0;
                    for (int y = 0; y < h; y++) {
                        for (int x = 0; x < w; x++) {
                            int argb = image.getRGB(column * w + x, row * h + y);
                            a += argb >>> 24;
                            r += argb >> 16 & 255;
                            g += argb >> 8 & 255;
                            b += argb & 255;
                        }
                    }
                    int n = w * h;
                    cells[row * COLUMNS + column] = (int) (a / n) << 24 | (int) (r / n) << 16 | (int) (g / n) << 8
                            | (int) (b / n);
                }
            }
            return cells;
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("YinClient").warn("Capa ilegível: " + file.getName(), e);
            return null;
        }
    }

    private static final class Entry {
        final long stamp;
        final int[] cells;
        long checkAt;

        Entry(long stamp, int[] cells) {
            this.stamp = stamp;
            this.cells = cells;
        }
    }
}
