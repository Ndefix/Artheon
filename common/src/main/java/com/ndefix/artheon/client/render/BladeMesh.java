package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Flat line geometry for the seal's rune star (XZ plane, y = 0). Rings are drawn with SingularityMesh#ring. */
final class BladeMesh {

    private BladeMesh() {
    }

    /** Star polygon {points/step}: every vertex of a regular polygon is connected to the one `step` places further. */
    static void star(VertexConsumer vc, Matrix4f m, float radius, int points, int step, float rotation,
                     float halfWidth, int r, int g, int b, int a) {
        for (int i = 0; i < points; i++) {
            float angle0 = rotation + (float) (Math.PI * 2.0) * i / points;
            float angle1 = rotation + (float) (Math.PI * 2.0) * ((i + step) % points) / points;
            segment(vc, m,
                    radius * Mth.cos(angle0), radius * Mth.sin(angle0),
                    radius * Mth.cos(angle1), radius * Mth.sin(angle1),
                    halfWidth, r, g, b, a);
        }
    }

    /** A flat strip between two points, both windings because the additive render type culls back faces. */
    static void segment(VertexConsumer vc, Matrix4f m, float x0, float z0, float x1, float z1, float halfWidth,
                        int r, int g, int b, int a) {
        float dx = x1 - x0;
        float dz = z1 - z0;
        float length = Mth.sqrt(dx * dx + dz * dz);
        if (length < 1.0E-4F) {
            return;
        }
        float nx = -dz / length * halfWidth;
        float nz = dx / length * halfWidth;

        vertex(vc, m, x0 + nx, z0 + nz, r, g, b, a);
        vertex(vc, m, x1 + nx, z1 + nz, r, g, b, a);
        vertex(vc, m, x1 - nx, z1 - nz, r, g, b, a);
        vertex(vc, m, x0 - nx, z0 - nz, r, g, b, a);

        vertex(vc, m, x0 - nx, z0 - nz, r, g, b, a);
        vertex(vc, m, x1 - nx, z1 - nz, r, g, b, a);
        vertex(vc, m, x1 + nx, z1 + nz, r, g, b, a);
        vertex(vc, m, x0 + nx, z0 + nz, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float z, int r, int g, int b, int a) {
        vc.addVertex(m, x, 0.0F, z).setColor(r, g, b, a);
    }
}