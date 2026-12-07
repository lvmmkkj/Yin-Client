package com.yinclient.moderno.ui;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

/**
 * Desenha uma figura 3D (faces em quadrilátero) com z-buffer, sombreamento e supersample, e devolve um PNG.
 * Funciona igual em todas as versões, porque não depende do renderizador do jogo.
 */
final class SoftFigure {

    /** Amostras por pixel de tela, em cada eixo; a borda sai suave ao reduzir. */
    private static final int SS = 3;

    private SoftFigure() {
    }

    /**
     * @param quads    quadrilátero por face: quatro vértices (x, y, z) em espaço do modelo, y para baixo
     * @param colors   cor ARGB de cada face
     * @param yaw      rotação em graus em volta do eixo vertical
     * @param width    largura da imagem em unidades da interface
     * @param height   altura da imagem em unidades da interface
     * @param scale    unidades da interface por unidade do modelo
     * @param cx       centro horizontal do modelo na imagem
     * @param cy       centro vertical do modelo na imagem
     */
    static byte[] render(List<float[]> quads, List<Integer> colors, float yaw, int width, int height, float scale,
                         float cx, float cy) throws IOException {
        int w = width * SS;
        int h = height * SS;
        float[] depth = new float[w * h];
        java.util.Arrays.fill(depth, Float.MAX_VALUE);
        int[] pixels = new int[w * h];
        double radians = Math.toRadians(yaw);
        float cos = (float) Math.cos(radians);
        float sin = (float) Math.sin(radians);
        float[] sx = new float[4];
        float[] sy = new float[4];
        float[] sz = new float[4];
        for (int q = 0; q < quads.size(); q++) {
            float[] p = quads.get(q);
            int argb = colors.get(q);
            if (argb >>> 24 == 0) {
                continue;
            }
            float[] r = new float[12];
            for (int v = 0; v < 4; v++) {
                float px = p[v * 3];
                float pz = p[v * 3 + 2];
                r[v * 3] = px * cos + pz * sin;
                r[v * 3 + 1] = p[v * 3 + 1];
                r[v * 3 + 2] = -px * sin + pz * cos;
            }
            // Normal da face no espaço girado, para a luz.
            float ux = r[3] - r[0];
            float uy = r[4] - r[1];
            float uz = r[5] - r[2];
            float vx = r[9] - r[0];
            float vy = r[10] - r[1];
            float vz = r[11] - r[2];
            float nx = uy * vz - uz * vy;
            float ny = uz * vx - ux * vz;
            float nz = ux * vy - uy * vx;
            float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            float light = 0.75F;
            if (length > 1e-6F) {
                light = 0.55F + 0.45F * Math.abs((nx * 0.35F + ny * 0.5F - nz * 0.8F) / length);
            }
            int shaded = (argb >>> 24) << 24
                    | Math.min(255, Math.round((argb >> 16 & 255) * light)) << 16
                    | Math.min(255, Math.round((argb >> 8 & 255) * light)) << 8
                    | Math.min(255, Math.round((argb & 255) * light));
            for (int v = 0; v < 4; v++) {
                sx[v] = (cx + r[v * 3] * scale) * SS;
                sy[v] = (cy + r[v * 3 + 1] * scale) * SS;
                sz[v] = r[v * 3 + 2];
            }
            triangle(depth, pixels, w, h, sx[0], sy[0], sz[0], sx[1], sy[1], sz[1], sx[2], sy[2], sz[2], shaded);
            triangle(depth, pixels, w, h, sx[0], sy[0], sz[0], sx[2], sy[2], sz[2], sx[3], sy[3], sz[3], shaded);
        }
        return encode(pixels, w, h, width, height);
    }

    /** Preenche um triângulo, guardando a face mais próxima de quem olha (menor z). */
    private static void triangle(float[] depth, int[] pixels, int w, int h, float x0, float y0, float z0, float x1,
                                 float y1, float z1, float x2, float y2, float z2, int argb) {
        float area = (x1 - x0) * (y2 - y0) - (x2 - x0) * (y1 - y0);
        if (Math.abs(area) < 1e-6F) {
            return;
        }
        int minX = Math.max(0, (int) Math.floor(Math.min(x0, Math.min(x1, x2))));
        int maxX = Math.min(w - 1, (int) Math.ceil(Math.max(x0, Math.max(x1, x2))));
        int minY = Math.max(0, (int) Math.floor(Math.min(y0, Math.min(y1, y2))));
        int maxY = Math.min(h - 1, (int) Math.ceil(Math.max(y0, Math.max(y1, y2))));
        for (int py = minY; py <= maxY; py++) {
            float y = py + 0.5F;
            for (int px = minX; px <= maxX; px++) {
                float x = px + 0.5F;
                float w0 = ((x1 - x) * (y2 - y) - (x2 - x) * (y1 - y)) / area;
                float w1 = ((x2 - x) * (y0 - y) - (x0 - x) * (y2 - y)) / area;
                float w2 = 1 - w0 - w1;
                if (w0 < 0 || w1 < 0 || w2 < 0) {
                    continue;
                }
                float z = w0 * z0 + w1 * z1 + w2 * z2;
                int index = py * w + px;
                if (z < depth[index]) {
                    depth[index] = z;
                    pixels[index] = argb;
                }
            }
        }
    }

    /** Reduz a imagem supersamplada, fazendo a média só dos pixels cobertos. */
    private static byte[] encode(int[] pixels, int w, int h, int width, int height) throws IOException {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                long a = 0;
                long r = 0;
                long g = 0;
                long b = 0;
                for (int dy = 0; dy < SS; dy++) {
                    for (int dx = 0; dx < SS; dx++) {
                        int c = pixels[(y * SS + dy) * w + x * SS + dx];
                        int alpha = c >>> 24;
                        if (alpha > 0) {
                            a += alpha;
                            r += (long) (c >> 16 & 255) * alpha;
                            g += (long) (c >> 8 & 255) * alpha;
                            b += (long) (c & 255) * alpha;
                        }
                    }
                }
                if (a > 0) {
                    int out = (int) (a / (SS * SS)) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
                    image.setRGB(x, y, out);
                }
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
