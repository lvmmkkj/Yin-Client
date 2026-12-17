package com.yinclient.moderno.ui;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.DeflaterOutputStream;

/**
 * Desenha uma figura 3D (faces em quadrilátero) com z-buffer, sombreamento e supersample, e devolve um PNG.
 * Funciona igual em todas as versões, porque não depende do renderizador do jogo. As medidas são em pixels
 * reais da janela, para a imagem não ser ampliada (e serrilhada) na tela.
 */
final class SoftFigure {

    private SoftFigure() {
    }

    /**
     * @param quads  quadrilátero por face: quatro vértices (x, y, z) em blocos, y para baixo
     * @param colors cor ARGB de cada face
     * @param yaw    giro em graus em volta do eixo vertical
     * @param pitch  inclinação em graus: positivo olha de cima
     * @param width  largura da imagem em pixels
     * @param height altura da imagem em pixels
     * @param scale  pixels por bloco
     * @param cx     centro horizontal do modelo na imagem, em pixels
     * @param cy     centro vertical do modelo na imagem, em pixels
     * @param ss     amostras por pixel em cada eixo (borda suave)
     */
    static byte[] render(List<float[]> quads, List<Integer> colors, float yaw, float pitch, int width, int height,
                         float scale, float cx, float cy, int ss) throws IOException {
        width = Math.max(1, width);
        height = Math.max(1, height);
        int w = width * ss;
        int h = height * ss;
        float[] depth = new float[w * h];
        Arrays.fill(depth, Float.MAX_VALUE);
        int[] pixels = new int[w * h];
        float cos = (float) Math.cos(Math.toRadians(yaw));
        float sin = (float) Math.sin(Math.toRadians(yaw));
        float pc = (float) Math.cos(Math.toRadians(pitch));
        float ps = (float) Math.sin(Math.toRadians(pitch));
        float[] sx = new float[4];
        float[] sy = new float[4];
        float[] sz = new float[4];
        float[] r = new float[12];
        for (int q = 0; q < quads.size(); q++) {
            float[] p = quads.get(q);
            int argb = colors.get(q);
            if (argb >>> 24 == 0) {
                continue;
            }
            for (int v = 0; v < 4; v++) {
                float px = p[v * 3];
                float py = p[v * 3 + 1];
                float pz = p[v * 3 + 2];
                float x1 = px * cos + pz * sin;
                float z1 = -px * sin + pz * cos;
                r[v * 3] = x1;
                r[v * 3 + 1] = py * pc - z1 * ps;
                r[v * 3 + 2] = py * ps + z1 * pc;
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
                sx[v] = (cx + r[v * 3] * scale) * ss;
                sy[v] = (cy + r[v * 3 + 1] * scale) * ss;
                sz[v] = r[v * 3 + 2];
            }
            triangle(depth, pixels, w, h, sx[0], sy[0], sz[0], sx[1], sy[1], sz[1], sx[2], sy[2], sz[2], shaded);
            triangle(depth, pixels, w, h, sx[0], sy[0], sz[0], sx[2], sy[2], sz[2], sx[3], sy[3], sz[3], shaded);
        }
        return encode(reduce(pixels, w, ss, width, height), width, height);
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
        float inv = 1 / area;
        for (int py = minY; py <= maxY; py++) {
            float y = py + 0.5F;
            for (int px = minX; px <= maxX; px++) {
                float x = px + 0.5F;
                float w0 = ((x1 - x) * (y2 - y) - (x2 - x) * (y1 - y)) * inv;
                float w1 = ((x2 - x) * (y0 - y) - (x0 - x) * (y2 - y)) * inv;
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
    private static int[] reduce(int[] pixels, int w, int ss, int width, int height) {
        if (ss == 1) {
            return pixels;
        }
        int[] out = new int[width * height];
        int samples = ss * ss;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                long a = 0;
                long r = 0;
                long g = 0;
                long b = 0;
                for (int dy = 0; dy < ss; dy++) {
                    int row = (y * ss + dy) * w + x * ss;
                    for (int dx = 0; dx < ss; dx++) {
                        int c = pixels[row + dx];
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
                    out[y * width + x] = (int) (a / samples) << 24 | (int) (r / a) << 16 | (int) (g / a) << 8
                            | (int) (b / a);
                }
            }
        }
        return out;
    }

    /** PNG com compressão rápida: a imagem é refeita muitas vezes por segundo. */
    static byte[] encode(int[] argb, int width, int height) throws IOException {
        ByteArrayOutputStream raw = new ByteArrayOutputStream(width * height + 1024);
        Deflater deflater = new Deflater(Deflater.BEST_SPEED);
        try (DeflaterOutputStream zip = new DeflaterOutputStream(raw, deflater, 1 << 16)) {
            byte[] row = new byte[1 + width * 4];
            for (int y = 0; y < height; y++) {
                row[0] = 0;
                for (int x = 0; x < width; x++) {
                    int c = argb[y * width + x];
                    int i = 1 + x * 4;
                    row[i] = (byte) (c >> 16);
                    row[i + 1] = (byte) (c >> 8);
                    row[i + 2] = (byte) c;
                    row[i + 3] = (byte) (c >>> 24);
                }
                zip.write(row);
            }
        } finally {
            deflater.end();
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream(raw.size() + 64);
        DataOutputStream data = new DataOutputStream(out);
        data.write(new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'});
        ByteArrayOutputStream header = new ByteArrayOutputStream();
        DataOutputStream ih = new DataOutputStream(header);
        ih.writeInt(width);
        ih.writeInt(height);
        ih.write(new byte[]{8, 6, 0, 0, 0});
        chunk(data, "IHDR", header.toByteArray());
        chunk(data, "IDAT", raw.toByteArray());
        chunk(data, "IEND", new byte[0]);
        return out.toByteArray();
    }

    private static void chunk(DataOutputStream out, String type, byte[] body) throws IOException {
        byte[] name = type.getBytes(java.nio.charset.StandardCharsets.US_ASCII);
        out.writeInt(body.length);
        out.write(name);
        out.write(body);
        CRC32 crc = new CRC32();
        crc.update(name);
        crc.update(body);
        out.writeInt((int) crc.getValue());
    }
}
