package com.yinclient.module.impl.visual.cosmetics;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.texture.DynamicTexture;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;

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
 * As imagens de capa do usuário, escolhidas no menu ou postas na pasta. Ficam só neste
 * computador: o arquivo é lido aqui, recortado no formato da capa e nunca é enviado a lugar
 * nenhum.
 */
public final class CapeImages {

    public static final int WIDTH = 160;
    public static final int HEIGHT = 256;
    private static final long MAX_BYTES = 20 * 1024 * 1024;
    private static final int MAX_SIDE = 12000;
    private static final int MAX_NAME = 32;
    private static final int MAX_FILES = 40;
    private static final long REFRESH_MILLIS = 2000;

    private final File folder;
    private final Map<String, Entry> loaded = new HashMap<String, Entry>();
    private List<String> names = Collections.emptyList();
    private long nextAt;

    CapeImages(File folder) {
        this.folder = folder;
    }

    /** A pasta, criada na primeira vez que for pedida. */
    public File folder() {
        if (!folder.isDirectory() && !folder.mkdirs()) {
            LogManager.getLogger("YinClient").warn("Não foi possível criar a pasta de capas");
        }
        return folder;
    }

    /** Os arquivos de imagem da pasta, em ordem alfabética; relidos a cada poucos segundos. */
    public List<String> names() {
        long now = System.currentTimeMillis();
        if (now >= nextAt) {
            nextAt = now + REFRESH_MILLIS;
            names = list(folder);
        }
        return names;
    }

    /**
     * Guarda na pasta uma cópia da imagem escolhida, já recortada no formato da capa. O original
     * não é alterado. Pode rodar fora da thread do jogo; depois, chame {@link #refresh}.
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
            LogManager.getLogger("YinClient").warn("Imagem ilegível: " + source.getName(), e);
            image = null;
        }
        if (image == null) {
            throw new IllegalArgumentException("Não deu para ler a imagem. Use PNG, JPG, GIF ou BMP.");
        }
        if (list(folder()).size() >= MAX_FILES) {
            throw new IllegalArgumentException("A pasta já tem " + MAX_FILES + " imagens. Apague alguma.");
        }
        File target = freeFile(folder(), baseName(source.getName()));
        if (!ImageIO.write(image, "png", target)) {
            throw new IOException("Sem gravador de PNG");
        }
        return target.getName();
    }

    /** Faz um arquivo recém-guardado aparecer na hora. */
    public void refresh(String name) {
        nextAt = 0;
        Entry entry = loaded.get(name);
        if (entry != null) {
            entry.checkAt = 0;
        }
    }

    /** O nome do original sem extensão e só com caracteres seguros. */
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

    /** Não sobrescreve nada: com o nome em uso, numera. */
    static File freeFile(File folder, String base) {
        File file = new File(folder, base + ".png");
        for (int i = 2; file.exists(); i++) {
            file = new File(folder, base + " " + i + ".png");
        }
        return file;
    }

    static List<String> list(File folder) {
        List<String> result = new ArrayList<String>();
        File[] files = folder.listFiles();
        if (files != null) {
            for (File file : files) {
                if (file.isFile() && isImageName(file.getName()) && file.length() <= MAX_BYTES) {
                    result.add(file.getName());
                }
            }
        }
        Collections.sort(result, String.CASE_INSENSITIVE_ORDER);
        return result.size() > MAX_FILES ? new ArrayList<String>(result.subList(0, MAX_FILES)) : result;
    }

    /** Só nomes simples de PNG ou JPG: o nome vem do perfil, que pode ter sido editado. */
    static boolean isImageName(String name) {
        String lower = name.toLowerCase(Locale.ROOT);
        return name.indexOf('/') < 0 && name.indexOf('\\') < 0 && name.indexOf(':') < 0
                && (lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg"));
    }

    /** @return a imagem já no formato da capa, ou {@code null} se o arquivo não servir */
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
                if (width > MAX_SIDE || height > MAX_SIDE) {
                    return null;
                }
                // Fotos grandes são lidas puladas, ainda com o dobro de detalhe da capa.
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

    /** @return a textura da imagem, ou -1 se ela não existir ou não puder ser lida */
    public int texture(String name) {
        if (name.isEmpty() || !isImageName(name)) {
            return -1;
        }
        long now = System.currentTimeMillis();
        Entry entry = loaded.get(name);
        if (entry != null && now < entry.checkAt) {
            return entry.id();
        }
        File file = new File(folder, name);
        long stamp = file.lastModified();
        if (entry == null || entry.stamp != stamp) {
            if (entry != null && entry.texture != null) {
                entry.texture.deleteGlTexture();
            }
            entry = new Entry(stamp, load(file));
            loaded.put(name, entry);
        }
        entry.checkAt = now + REFRESH_MILLIS;
        return entry.id();
    }

    /** A imagem em 2D, para o catálogo. @return falso se o arquivo não puder ser lido */
    public boolean draw(String name, int x, int y, int width, int height) {
        int texture = texture(name);
        if (texture < 0) {
            return false;
        }
        GlStateManager.enableTexture2D();
        GlStateManager.bindTexture(texture);
        GlStateManager.color(1, 1, 1, 1);
        Gui.drawScaledCustomSizeModalRect(x, y, 0, 0, WIDTH, HEIGHT, width, height, WIDTH, HEIGHT);
        return true;
    }

    private static DynamicTexture load(File file) {
        try {
            BufferedImage image = read(file);
            if (image == null) {
                return null;
            }
            DynamicTexture texture = new DynamicTexture(image);
            GlStateManager.bindTexture(texture.getGlTextureId());
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
            return texture;
        } catch (IOException | RuntimeException e) {
            LogManager.getLogger("YinClient").warn("Capa ilegível: " + file.getName(), e);
            return null;
        }
    }

    private static final class Entry {
        final long stamp;
        final DynamicTexture texture;
        long checkAt;

        Entry(long stamp, DynamicTexture texture) {
            this.stamp = stamp;
            this.texture = texture;
        }

        int id() {
            return texture == null ? -1 : texture.getGlTextureId();
        }
    }
}
