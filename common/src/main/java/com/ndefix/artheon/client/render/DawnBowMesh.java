package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;

/**
 * Blocky geometry of the Arc of the Dawn, in the style of vanilla entities: textured boxes (the bow) and a pixel
 * sprite on two crossing planes (the arrow, like a vanilla arrow). Vertices are in the space of the entity
 * position, already oriented in world space, so the PoseStack only has to translate.
 * Uses static scratch fields: render thread only, no allocation per frame.
 */
final class DawnBowMesh {

    // Cells of dawn_bow.png: 2x2 px each, 8 per row.
    static final int GOLD = 0;
    static final int GOLD_DARK = 1;
    static final int BLUE = 2;
    static final int WHITE = 3;
    static final int GRIP = 4;
    static final int BLUE_DARK = 5;

    private static final int CELLS_PER_ROW = 8;
    private static final float CELL = 2.0F / 16.0F;
    /** Keeps the sampling inside the cell, so neighbouring cells never bleed in. */
    private static final float INSET = 0.02F / 16.0F;

    /** The three unit axes of the box being drawn: x, y, z of axis 0, then of axis 1, then of axis 2. */
    private static final float[] AXES = new float[9];
    private static final float[] HALF = new float[3];

    private DawnBowMesh() {
    }

    /** Length of the arrow sprite, from the end of the fletching to the tip of the head. */
    static float arrowLength(float power, float scale) {
        return Mth.lerp(power, 1.2F, 3.0F) * scale;
    }

    static void setAxes(float a0x, float a0y, float a0z, float a1x, float a1y, float a1z,
                        float a2x, float a2y, float a2z) {
        AXES[0] = a0x;
        AXES[1] = a0y;
        AXES[2] = a0z;
        AXES[3] = a1x;
        AXES[4] = a1y;
        AXES[5] = a1z;
        AXES[6] = a2x;
        AXES[7] = a2y;
        AXES[8] = a2z;
    }

    /** Axis 0 = the unit vector d, axes 1 and 2 perpendicular to it. False if they cannot be built. */
    static boolean setAxesAlong(float dx, float dy, float dz) {
        float hx = Math.abs(dy) > 0.9F ? 1.0F : 0.0F;
        float hy = Math.abs(dy) > 0.9F ? 0.0F : 1.0F;
        // e1 = d x h
        float x = -dz * hy;
        float y = dz * hx;
        float z = dx * hy - dy * hx;
        float length = Mth.sqrt(x * x + y * y + z * z);
        if (length < 1.0E-4F) {
            return false;
        }
        float e1x = x / length;
        float e1y = y / length;
        float e1z = z / length;
        // e2 = d x e1
        float e2x = dy * e1z - dz * e1y;
        float e2y = dz * e1x - dx * e1z;
        float e2z = dx * e1y - dy * e1x;
        setAxes(dx, dy, dz, e1x, e1y, e1z, e2x, e2y, e2z);
        return true;
    }

    /**
     * A textured box centered at (cx, cy, cz) with the given half extents along the current axes. Every face shows
     * one palette cell. The face normals are real, so the vanilla entity shader shades the faces like blocks.
     */
    static void box(VertexConsumer vc, PoseStack.Pose pose, float cx, float cy, float cz,
                    float h0, float h1, float h2, int cell, int alpha) {
        HALF[0] = h0;
        HALF[1] = h1;
        HALF[2] = h2;
        float u0 = (cell % CELLS_PER_ROW) * CELL + INSET;
        float v0 = (cell / CELLS_PER_ROW) * CELL + INSET;
        float u1 = u0 + CELL - 2.0F * INSET;
        float v1 = v0 + CELL - 2.0F * INSET;

        for (int axis = 0; axis < 3; axis++) {
            int i = (axis + 1) % 3;
            int j = (axis + 2) % 3;
            float ix = AXES[i * 3] * HALF[i];
            float iy = AXES[i * 3 + 1] * HALF[i];
            float iz = AXES[i * 3 + 2] * HALF[i];
            float jx = AXES[j * 3] * HALF[j];
            float jy = AXES[j * 3 + 1] * HALF[j];
            float jz = AXES[j * 3 + 2] * HALF[j];
            for (int sign = -1; sign <= 1; sign += 2) {
                float nx = AXES[axis * 3] * sign;
                float ny = AXES[axis * 3 + 1] * sign;
                float nz = AXES[axis * 3 + 2] * sign;
                float fx = cx + nx * HALF[axis];
                float fy = cy + ny * HALF[axis];
                float fz = cz + nz * HALF[axis];
                vertex(vc, pose, fx - ix - jx, fy - iy - jy, fz - iz - jz, u0, v1, nx, ny, nz, alpha);
                vertex(vc, pose, fx + ix - jx, fy + iy - jy, fz + iz - jz, u1, v1, nx, ny, nz, alpha);
                vertex(vc, pose, fx + ix + jx, fy + iy + jy, fz + iz + jz, u1, v0, nx, ny, nz, alpha);
                vertex(vc, pose, fx - ix + jx, fy - iy + jy, fz - iz + jz, u0, v0, nx, ny, nz, alpha);
            }
        }
    }

    /** A thin box from A to B (the string). */
    static void beam(VertexConsumer vc, PoseStack.Pose pose, float x0, float y0, float z0, float x1, float y1, float z1,
                     float halfThickness, int cell, int alpha) {
        float dx = x1 - x0;
        float dy = y1 - y0;
        float dz = z1 - z0;
        float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 1.0E-4F || !setAxesAlong(dx / length, dy / length, dz / length)) {
            return;
        }
        box(vc, pose, (x0 + x1) * 0.5F, (y0 + y1) * 0.5F, (z0 + z1) * 0.5F,
                length * 0.5F, halfThickness, halfThickness, cell, alpha);
    }

    /**
     * The arrow, drawn like a vanilla arrow: dawn_arrow.png (tip on the right) on two flat planes that cross along
     * the flight direction. The tail is at (tx, ty, tz), d must be a unit vector. Not shaded: it glows.
     */
    static void arrowSprite(VertexConsumer vc, PoseStack.Pose pose, float tx, float ty, float tz,
                            float dx, float dy, float dz, float length, int alpha) {
        if (!setAxesAlong(dx, dy, dz)) {
            return;
        }
        // The texture is 32x8: the half width is a quarter of the half length... i.e. length / 8.
        float w = length / 8.0F;
        float hx = tx + dx * length;
        float hy = ty + dy * length;
        float hz = tz + dz * length;
        for (int plane = 0; plane < 2; plane++) {
            int o = plane == 0 ? 3 : 6;
            float ex = AXES[o] * w;
            float ey = AXES[o + 1] * w;
            float ez = AXES[o + 2] * w;
            flat(vc, pose, tx + ex, ty + ey, tz + ez, 0.0F, 0.0F, alpha);
            flat(vc, pose, hx + ex, hy + ey, hz + ez, 1.0F, 0.0F, alpha);
            flat(vc, pose, hx - ex, hy - ey, hz - ez, 1.0F, 1.0F, alpha);
            flat(vc, pose, tx - ex, ty - ey, tz - ez, 0.0F, 1.0F, alpha);
        }
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                               float nx, float ny, float nz, int alpha) {
        vc.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(pose, nx, ny, nz);
    }

    /** Same normal on every vertex, so the sprite has the same brightness from every side. */
    private static void flat(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                             int alpha) {
        vc.addVertex(pose, x, y, z)
                .setColor(255, 255, 255, alpha)
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }
}