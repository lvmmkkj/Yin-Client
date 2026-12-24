package com.yinclient.moderno.ui;

import com.yinclient.staff.common.Role;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Os ícones de cargo ao lado dos nicks, das mesmas imagens do 1.8.9, já no tamanho pedido. */
public final class RoleArt {

    private RoleArt() {
    }

    public static byte[] role(Role role, int pixels) throws IOException {
        switch (role) {
            case DONO:
                return icon("owner", pixels);
            case DESENVOLVEDOR:
                return icon("dev", pixels);
            case GERENTE:
                return icon("admin", pixels);
            case MODERADOR:
                return icon("mod", pixels);
            case AJUDANTE:
                return icon("helper", pixels);
            default:
                return client(pixels);
        }
    }

    public static byte[] client(int pixels) throws IOException {
        return icon("user", pixels);
    }

    public static byte[] suspended(int pixels) throws IOException {
        return icon("banned", pixels);
    }

    private static byte[] icon(String name, int pixels) throws IOException {
        BufferedImage source;
        try (InputStream in = RoleArt.class.getResourceAsStream("/assets/yinclient/textures/tab/yin_tab_" + name + ".png")) {
            if (in == null) {
                throw new IOException("Ícone ausente: " + name);
            }
            source = ImageIO.read(in);
        }
        BufferedImage image = new BufferedImage(pixels, pixels, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.drawImage(source, 0, 0, pixels, pixels, null);
        g.dispose();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
