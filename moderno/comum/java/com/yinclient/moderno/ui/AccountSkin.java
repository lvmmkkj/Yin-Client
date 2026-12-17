package com.yinclient.moderno.ui;

import com.yinclient.moderno.core.Platform;
import com.yinclient.skin.SkinLibrary;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

/**
 * A skin da conta para a prévia de cosméticos: baixada da Mojang uma vez por nick, em segundo plano.
 * Vale no menu (sem jogador) e em servidores que mostram outra skin.
 */
final class AccountSkin {

    private static volatile String nick;
    private static volatile int[] pixels;
    private static volatile boolean thin;
    private static volatile boolean fetching;

    private AccountSkin() {
    }

    /** Os pixels da skin da conta original, ou {@code null} enquanto não chegam (ou em conta pirata). */
    static int[] pixels(Platform platform) {
        String name = platform.nickname();
        if (name == null || name.isEmpty() || platform.offlineAccount()) {
            return null;
        }
        if (!name.equalsIgnoreCase(nick)) {
            nick = name;
            pixels = null;
            fetching = false;
        }
        if (pixels == null && !fetching) {
            fetching = true;
            Thread thread = new Thread(() -> {
                boolean[] slim = new boolean[1];
                int[] found = decode(SkinLibrary.mojangSkin(name, slim));
                if (name.equalsIgnoreCase(nick) && found != null) {
                    thin = slim[0] || isThin(found);
                    pixels = found;
                }
            }, "Yin Client - skin da conta");
            thread.setDaemon(true);
            thread.start();
        }
        return pixels;
    }

    static boolean thin() {
        return thin;
    }

    /** PNG de skin em 64 x 64 ARGB; as antigas (64 x 32) ganham braço e perna esquerdos copiados. */
    static int[] decode(byte[] png) {
        if (png == null) {
            return null;
        }
        try {
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null || image.getWidth() != 64 || (image.getHeight() != 64 && image.getHeight() != 32)) {
                return null;
            }
            int[] out = new int[64 * 64];
            image.getRGB(0, 0, 64, image.getHeight(), out, 0, 64);
            if (image.getHeight() == 32) {
                copy(out, 0, 16, 16, 48);
                copy(out, 40, 16, 32, 48);
                // O "chapéu" das antigas é ignorado quando cobre tudo, como no jogo.
                for (int y = 0; y < 16; y++) {
                    for (int x = 32; x < 64; x++) {
                        out[y * 64 + x] = 0;
                    }
                }
            }
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static void copy(int[] skin, int fromX, int fromY, int toX, int toY) {
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                skin[(toY + y) * 64 + toX + x] = skin[(fromY + y) * 64 + fromX + x];
            }
        }
    }

    /** Skin de braço fino: as colunas 54 e 55 do braço ficam transparentes. */
    static boolean isThin(int[] skin) {
        for (int y = 20; y < 32; y++) {
            if (skin[y * 64 + 54] >>> 24 != 0 || skin[y * 64 + 55] >>> 24 != 0) {
                return false;
            }
        }
        return true;
    }
}
