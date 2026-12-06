package com.yinclient.moderno.game;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yinclient.moderno.core.WorldPainter;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;

/** Desenha com as linhas e os quadrados de depuração do jogo, que têm a espessura fixa. */
public final class LinePainter implements WorldPainter {

    private final PoseStack.Pose matrices;
    private final MultiBufferSource.BufferSource buffers;
    private final double cameraX;
    private final double cameraY;
    private final double cameraZ;

    public LinePainter(PoseStack poses, MultiBufferSource.BufferSource buffers, double x, double y, double z) {
        this.matrices = poses.last();
        this.buffers = buffers;
        this.cameraX = x;
        this.cameraY = y;
        this.cameraZ = z;
    }

    @Override
    public void box(double[] b, int argb, float width) {
        // Quatro arestas em cada direção.
        for (int i = 0; i < 2; i++) {
            for (int j = 0; j < 2; j++) {
                line(b[0], b[1 + 3 * i], b[2 + 3 * j], b[3], b[1 + 3 * i], b[2 + 3 * j], argb, width);
                line(b[3 * i], b[1], b[2 + 3 * j], b[3 * i], b[4], b[2 + 3 * j], argb, width);
                line(b[3 * i], b[1 + 3 * j], b[2], b[3 * i], b[1 + 3 * j], b[5], argb, width);
            }
        }
    }

    @Override
    public void line(double x0, double y0, double z0, double x1, double y1, double z1, int argb, float width) {
        float dx = (float) (x1 - x0);
        float dy = (float) (y1 - y0);
        float dz = (float) (z1 - z0);
        float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (length <= 0) {
            return;
        }
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        vertex(lines, x0, y0, z0, argb, dx / length, dy / length, dz / length);
        vertex(lines, x1, y1, z1, argb, dx / length, dy / length, dz / length);
    }

    private void vertex(VertexConsumer lines, double worldX, double worldY, double worldZ, int argb,
                        float nx, float ny, float nz) {
        float x = (float) (worldX - cameraX);
        float y = (float) (worldY - cameraY);
        float z = (float) (worldZ - cameraZ);
        lines.vertex(matrices.pose(), x, y, z).color(red(argb), green(argb), blue(argb), alpha(argb))
                .normal(matrices.normal(), nx, ny, nz).endVertex();
    }

    @Override
    public void fill(double[] b, int argb) {
        VertexConsumer quads = buffers.getBuffer(RenderType.debugQuads());
        for (int side = 0; side < 2; side++) {
            double x = b[3 * side];
            double y = b[1 + 3 * side];
            double z = b[2 + 3 * side];
            quad(quads, argb, x, b[1], b[2], x, b[4], b[2], x, b[4], b[5], x, b[1], b[5]);
            quad(quads, argb, b[0], y, b[2], b[3], y, b[2], b[3], y, b[5], b[0], y, b[5]);
            quad(quads, argb, b[0], b[1], z, b[3], b[1], z, b[3], b[4], z, b[0], b[4], z);
        }
    }

    private void quad(VertexConsumer quads, int argb, double... points) {
        for (int i = 0; i < points.length; i += 3) {
            quads.vertex(matrices.pose(), (float) (points[i] - cameraX), (float) (points[i + 1] - cameraY),
                    (float) (points[i + 2] - cameraZ)).color(red(argb), green(argb), blue(argb), alpha(argb))
                    .endVertex();
        }
    }

    /** Envia já, enquanto as matrizes do mundo ainda valem. */
    public void flush() {
        buffers.endBatch(RenderType.debugQuads());
        buffers.endBatch(RenderType.lines());
    }

    private static int red(int argb) {
        return argb >> 16 & 255;
    }

    private static int green(int argb) {
        return argb >> 8 & 255;
    }

    private static int blue(int argb) {
        return argb & 255;
    }

    private static int alpha(int argb) {
        return argb >>> 24;
    }
}
