package com.yinclient.moderno.game;

import com.yinclient.moderno.core.WorldPainter;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Desenha com os "gizmos" do jogo, que respeitam o que está na frente. */
public final class GizmoPainter implements WorldPainter {

    private static AABB bounds(double[] b) {
        return new AABB(b[0], b[1], b[2], b[3], b[4], b[5]);
    }

    @Override
    public void box(double[] box, int argb, float width) {
        Gizmos.cuboid(bounds(box), GizmoStyle.stroke(argb, width));
    }

    @Override
    public void fill(double[] box, int argb) {
        Gizmos.cuboid(bounds(box), GizmoStyle.fill(argb));
    }

    @Override
    public void line(double x0, double y0, double z0, double x1, double y1, double z1, int argb, float width) {
        Gizmos.line(new Vec3(x0, y0, z0), new Vec3(x1, y1, z1), argb, width);
    }
}
