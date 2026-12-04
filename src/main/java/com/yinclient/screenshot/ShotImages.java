package com.yinclient.screenshot;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.datatransfer.UnsupportedFlavorException;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.util.Locale;

/** Leitura, redução e cópia de capturas. Use fora da thread do jogo. */
public final class ShotImages {

    private ShotImages() {
    }

    /** A imagem reduzida, se preciso, para no máximo {@code maxWidth} de largura. */
    public static BufferedImage thumbnail(File file, int maxWidth) throws IOException {
        BufferedImage image = read(file);
        int width = Math.min(maxWidth, image.getWidth());
        int height = Math.max(1, Math.round(image.getHeight() * width / (float) image.getWidth()));
        return redraw(image, width, height);
    }

    public static void copy(File file) throws IOException {
        // No macOS, a área de transferência do Java trava o jogo.
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("mac")) {
            throw new IOException("Copiar a imagem não funciona no macOS; use Abrir pasta");
        }
        BufferedImage image = read(file);
        final BufferedImage opaque = redraw(image, image.getWidth(), image.getHeight());
        try {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new Transferable() {
                @Override
                public DataFlavor[] getTransferDataFlavors() {
                    return new DataFlavor[]{DataFlavor.imageFlavor};
                }

                @Override
                public boolean isDataFlavorSupported(DataFlavor flavor) {
                    return DataFlavor.imageFlavor.equals(flavor);
                }

                @Override
                public Object getTransferData(DataFlavor flavor) throws UnsupportedFlavorException {
                    if (!isDataFlavorSupported(flavor)) {
                        throw new UnsupportedFlavorException(flavor);
                    }
                    return opaque;
                }
            }, null);
        } catch (RuntimeException e) {
            throw new IOException("O sistema não aceitou a imagem na área de transferência", e);
        }
    }

    private static BufferedImage read(File file) throws IOException {
        BufferedImage image = ImageIO.read(file);
        if (image == null) {
            throw new IOException("Não foi possível ler " + file.getName());
        }
        return image;
    }

    private static BufferedImage redraw(BufferedImage source, int width, int height) {
        BufferedImage result = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D graphics = result.createGraphics();
        graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        graphics.drawImage(source, 0, 0, width, height, null);
        graphics.dispose();
        return result;
    }
}
