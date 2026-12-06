package com.yinclient.module.impl.performance;

/** Linha de visão através da grade de blocos. */
public final class Occlusion {

    /** Verdadeiro para um bloco que esconde tudo o que está atrás. */
    public interface Opaque {
        boolean at(int x, int y, int z);
    }

    private Occlusion() {
    }

    /**
     * Percorre as células entre os dois pontos. As células das pontas não contam: o olho e o
     * alvo podem encostar em um bloco sem estar escondidos por ele.
     */
    static boolean clear(Opaque blocks, double fromX, double fromY, double fromZ,
                         double toX, double toY, double toZ) {
        int x = floor(fromX);
        int y = floor(fromY);
        int z = floor(fromZ);
        int endX = floor(toX);
        int endY = floor(toY);
        int endZ = floor(toZ);
        double dx = toX - fromX;
        double dy = toY - fromY;
        double dz = toZ - fromZ;
        int stepX = dx > 0 ? 1 : -1;
        int stepY = dy > 0 ? 1 : -1;
        int stepZ = dz > 0 ? 1 : -1;
        // Fração do caminho até a próxima fronteira em cada eixo, e entre duas fronteiras.
        double nextX = first(fromX, x, dx);
        double nextY = first(fromY, y, dy);
        double nextZ = first(fromZ, z, dz);
        double everyX = dx == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dx);
        double everyY = dy == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dy);
        double everyZ = dz == 0 ? Double.POSITIVE_INFINITY : Math.abs(1 / dz);
        int steps = Math.abs(endX - x) + Math.abs(endY - y) + Math.abs(endZ - z);
        for (int i = 1; i < steps; i++) {
            if (nextX <= nextY && nextX <= nextZ) {
                x += stepX;
                nextX += everyX;
            } else if (nextY <= nextZ) {
                y += stepY;
                nextY += everyY;
            } else {
                z += stepZ;
                nextZ += everyZ;
            }
            if (blocks.at(x, y, z)) {
                return false;
            }
        }
        return true;
    }

    private static double first(double from, int cell, double delta) {
        if (delta == 0) {
            return Double.POSITIVE_INFINITY;
        }
        return (delta > 0 ? cell + 1 - from : from - cell) / Math.abs(delta);
    }

    private static int floor(double value) {
        int cut = (int) value;
        return value < cut ? cut - 1 : cut;
    }

    /** @return verdadeiro se algum canto ou o centro da caixa pode ser visto do olho. */
    public static boolean visible(Opaque blocks, double eyeX, double eyeY, double eyeZ,
                           double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        if (clear(blocks, eyeX, eyeY, eyeZ, (minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2)) {
            return true;
        }
        for (int corner = 0; corner < 8; corner++) {
            if (clear(blocks, eyeX, eyeY, eyeZ, (corner & 1) == 0 ? minX : maxX,
                    (corner & 2) == 0 ? minY : maxY, (corner & 4) == 0 ? minZ : maxZ)) {
                return true;
            }
        }
        return false;
    }
}
