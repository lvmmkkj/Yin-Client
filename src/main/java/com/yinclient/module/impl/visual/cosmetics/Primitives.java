package com.yinclient.module.impl.visual.cosmetics;

/** Traços e sólidos que os modelos dos cosméticos usam. */
final class Primitives {

    private Primitives() {
    }

    /** Ponto de uma curva de Bézier quadrática. */
    static double bez(double a, double b, double c, double t) {
        return (1 - t) * (1 - t) * a + 2 * (1 - t) * t * b + t * t * c;
    }

    /** Traço de espessura variável no plano das asas. */
    static void stroke(int color, double ax, double ay, double bx, double by, double wa, double wb, double z) {
        double length = Math.max(0.001, Math.hypot(bx - ax, by - ay));
        double nx = -(by - ay) / length / 2;
        double ny = (bx - ax) / length / 2;
        Mesh.quad(color, ax + nx * wa, ay + ny * wa, z, bx + nx * wb, by + ny * wb, z, bx - nx * wb, by - ny * wb, z,
                ax - nx * wa, ay - ny * wa, z);
    }

    /** Polígono cheio, em leque a partir do centro. */
    static void shape(int color, double[] p, double z) {
        int n = p.length / 2;
        double cx = 0;
        double cy = 0;
        for (int i = 0; i < n; i++) {
            cx += p[i * 2] / n;
            cy += p[i * 2 + 1] / n;
        }
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            Mesh.triangle(color, cx, cy, z, p[i * 2], p[i * 2 + 1], z, p[j * 2], p[j * 2 + 1], z);
        }
    }

    /** Parede redonda entre duas alturas (cilindro, cone ou um pedaço torto de um deles). */
    static void tube(int color, int sides, double x0, double y0, double z0, double r0, double x1, double y1,
                             double z1, double r1) {
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            double b = Math.PI * 2 * (i + 1) / sides;
            int tone = Mesh.shade(color, (float) (0.82 + 0.22 * Math.cos((a + b) / 2 - 4.2)));
            Mesh.quad(tone, x0 + Math.cos(a) * r0, y0, z0 + Math.sin(a) * r0, x0 + Math.cos(b) * r0, y0,
                    z0 + Math.sin(b) * r0, x1 + Math.cos(b) * r1, y1, z1 + Math.sin(b) * r1,
                    x1 + Math.cos(a) * r1, y1, z1 + Math.sin(a) * r1);
        }
    }

    /** Arruela deitada; com raio de dentro zero, um disco. */
    static void washer(int color, double y, double inner, double outer) {
        for (int i = 0; i < 20; i++) {
            double a = Math.PI * 2 * i / 20;
            double b = Math.PI * 2 * (i + 1) / 20;
            Mesh.quad(color, Math.cos(a) * inner, y, Math.sin(a) * inner, Math.cos(a) * outer, y, Math.sin(a) * outer,
                    Math.cos(b) * outer, y, Math.sin(b) * outer, Math.cos(b) * inner, y, Math.sin(b) * inner);
        }
    }

    static void ball(int color, double x, double y, double z, double radius) {
        for (int i = 0; i < 6; i++) {
            double a = -Math.PI / 2 + Math.PI * i / 6;
            double b = -Math.PI / 2 + Math.PI * (i + 1) / 6;
            tube(Mesh.shade(color, 1.14F - i * 0.07F), 10, x, y + Math.sin(a) * radius, z, Math.cos(a) * radius, x,
                    y + Math.sin(b) * radius, z, Math.cos(b) * radius);
        }
    }

    /** Placa de contorno {x, y...} com espessura, entre as profundidades z0 (frente) e z1. */
    static void prism(int color, double[] p, double z0, double z1) {
        shape(color, p, z0);
        shape(Mesh.shade(color, 0.82F), p, z1);
        int n = p.length / 2;
        for (int i = 0; i < n; i++) {
            int j = (i + 1) % n;
            Mesh.quad(Mesh.shade(color, 0.68F), p[i * 2], p[i * 2 + 1], z0, p[j * 2], p[j * 2 + 1], z0, p[j * 2],
                    p[j * 2 + 1], z1, p[i * 2], p[i * 2 + 1], z1);
        }
    }

    // ==== Estilo Realista (volumes arredondados) e acessórios do estilo Pixel ====

    /** Haste entre dois pontos quaisquer, afinando de ra para rb; com 4 lados, é uma barra quadrada. */
    static void rod(int color, int sides, double ax, double ay, double az, double bx, double by, double bz,
                            double ra, double rb) {
        double dx = bx - ax;
        double dy = by - ay;
        double dz = bz - az;
        double length = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
        dx /= length;
        dy /= length;
        dz /= length;
        boolean flat = Math.abs(dz) > 0.9;
        double ux = flat ? 0 : dy;
        double uy = flat ? dz : -dx;
        double uz = flat ? -dy : 0;
        double norm = Math.max(0.001, Math.sqrt(ux * ux + uy * uy + uz * uz));
        ux /= norm;
        uy /= norm;
        uz /= norm;
        double vx = dy * uz - dz * uy;
        double vy = dz * ux - dx * uz;
        double vz = dx * uy - dy * ux;
        for (int i = 0; i < sides; i++) {
            double a = Math.PI * 2 * i / sides;
            double b = Math.PI * 2 * (i + 1) / sides;
            double ca = Math.cos(a);
            double sa = Math.sin(a);
            double cb = Math.cos(b);
            double sb = Math.sin(b);
            int tone = Mesh.shade(color, (float) (0.86 + 0.2 * Math.cos((a + b) / 2 - 0.8)));
            Mesh.quad(tone, ax + (ux * ca + vx * sa) * ra, ay + (uy * ca + vy * sa) * ra, az + (uz * ca + vz * sa) * ra,
                    ax + (ux * cb + vx * sb) * ra, ay + (uy * cb + vy * sb) * ra, az + (uz * cb + vz * sb) * ra,
                    bx + (ux * cb + vx * sb) * rb, by + (uy * cb + vy * sb) * rb, bz + (uz * cb + vz * sb) * rb,
                    bx + (ux * ca + vx * sa) * rb, by + (uy * ca + vy * sa) * rb, bz + (uz * ca + vz * sa) * rb);
        }
    }

    /** Pedra facetada: um octaedro, com a ponta de cima na altura dada. */
    static void gem(int color, double x, double y, double z, double r, double up) {
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 2 * i;
            double b = Math.PI / 2 * (i + 1);
            float light = (float) (0.92 + 0.2 * Math.cos(a - 3.6));
            Mesh.triangle(Mesh.shade(color, light * 1.08F), x, y - up, z, x + Math.cos(a) * r, y, z + Math.sin(a) * r,
                    x + Math.cos(b) * r, y, z + Math.sin(b) * r);
            Mesh.triangle(Mesh.shade(color, light * 0.8F), x, y + r, z, x + Math.cos(a) * r, y, z + Math.sin(a) * r,
                    x + Math.cos(b) * r, y, z + Math.sin(b) * r);
        }
    }

    /** Pena grossa de ponta arredondada, como as orelhas e os laços: uma placa com espessura. */
    static void plume(int color, double bx, double by, double tx, double ty, double width, double half) {
        double dx = tx - bx;
        double dy = ty - by;
        double length = Math.max(0.001, Math.hypot(dx, dy));
        double nx = -dy / length * width / 2;
        double ny = dx / length * width / 2;
        prism(color, new double[]{bx + nx * 0.7, by + ny * 0.7, bx + dx * 0.7 + nx, by + dy * 0.7 + ny,
                bx + dx * 0.9 + nx * 0.65, by + dy * 0.9 + ny * 0.65, tx, ty,
                bx + dx * 0.9 - nx * 0.65, by + dy * 0.9 - ny * 0.65, bx + dx * 0.7 - nx, by + dy * 0.7 - ny,
                bx - nx * 0.7, by - ny * 0.7}, half, -half);
    }
}
