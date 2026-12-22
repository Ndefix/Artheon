package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;

/**
 * Axis-aligned boxes in plain colour (vertex format POSITION_COLOR, quads). Every face is written with both
 * windings, so the result does not depend on face culling (same approach as CubeMesh).
 */
final class BoxMesh {

    private BoxMesh() {
    }

    static void box(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                    int r, int g, int b, int a) {
        quad(vc, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, r, g, b, a); // +Y
        quad(vc, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, r, g, b, a); // -Y
        quad(vc, m, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, r, g, b, a); // +X
        quad(vc, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a); // -X
        quad(vc, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a); // +Z
        quad(vc, m, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, r, g, b, a); // -Z
    }

    /** The 12 edges of the box as thin boxes of thickness t (drawn inside the given bounds). */
    static void outline(VertexConsumer vc, Matrix4f m, float x0, float y0, float z0, float x1, float y1, float z1,
                        float t, int r, int g, int b, int a) {
        for (int i = 0; i < 4; i++) {
            boolean high1 = (i & 1) != 0;
            boolean high2 = (i & 2) != 0;

            float yLow = high1 ? y1 - t : y0;
            float zLow = high2 ? z1 - t : z0;
            float xLow = high1 ? x1 - t : x0;
            float yLow2 = high2 ? y1 - t : y0;

            // Edge along X.
            box(vc, m, x0, yLow, zLow, x1, yLow + t, zLow + t, r, g, b, a);
            // Edge along Y.
            box(vc, m, xLow, y0, zLow, xLow + t, y1, zLow + t, r, g, b, a);
            // Edge along Z.
            box(vc, m, xLow, yLow2, z0, xLow + t, yLow2 + t, z1, r, g, b, a);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m,
                             float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz,
                             int r, int g, int b, int a) {
        vertex(vc, m, ax, ay, az, r, g, b, a);
        vertex(vc, m, bx, by, bz, r, g, b, a);
        vertex(vc, m, cx, cy, cz, r, g, b, a);
        vertex(vc, m, dx, dy, dz, r, g, b, a);

        vertex(vc, m, dx, dy, dz, r, g, b, a);
        vertex(vc, m, cx, cy, cz, r, g, b, a);
        vertex(vc, m, bx, by, bz, r, g, b, a);
        vertex(vc, m, ax, ay, az, r, g, b, a);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, int r, int g, int b, int a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, a);
    }
}
