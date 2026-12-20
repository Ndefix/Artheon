package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.dawn.DawnArcStats;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;


/**
 * Procedural geometry of the Arc of the Dawn for RenderType#lightning (position + colour, quads, additive).
 * Camera-facing ribbons (bow, string), the arrow (shaft, barbed head and fletching on two crossing planes, so it
 * reads as an arrow from every side), soft round glows and streaks (arrow trail). Triangles are written as quads
 * with a repeated vertex, and every face with both windings, because the render type culls back faces.
 * Uses static scratch arrays: render thread only, no allocation per frame.
 */
final class DawnBowMesh {

    static final int MAX_POINTS = 24;

    /** Polyline of the next ribbon, filled by the caller. */
    static final float[] PX = new float[MAX_POINTS];
    static final float[] PY = new float[MAX_POINTS];
    static final float[] PZ = new float[MAX_POINTS];

    private static final float[] QX = new float[MAX_POINTS];
    private static final float[] QY = new float[MAX_POINTS];
    private static final float[] QZ = new float[MAX_POINTS];
    private static final float[] SX = new float[MAX_POINTS];
    private static final float[] SY = new float[MAX_POINTS];
    private static final float[] SZ = new float[MAX_POINTS];

    private static final int GLOW_SEGMENTS = 12;
    private static final float[] GLOW_COS = new float[GLOW_SEGMENTS];
    private static final float[] GLOW_SIN = new float[GLOW_SEGMENTS];
    private static final float[] IN_X = new float[GLOW_SEGMENTS];
    private static final float[] IN_Y = new float[GLOW_SEGMENTS];
    private static final float[] IN_Z = new float[GLOW_SEGMENTS];
    private static final float[] OUT_X = new float[GLOW_SEGMENTS];
    private static final float[] OUT_Y = new float[GLOW_SEGMENTS];
    private static final float[] OUT_Z = new float[GLOW_SEGMENTS];

    static {
        for (int i = 0; i < GLOW_SEGMENTS; i++) {
            float angle = Mth.TWO_PI * i / GLOW_SEGMENTS;
            GLOW_COS[i] = Mth.cos(angle);
            GLOW_SIN[i] = Mth.sin(angle);
        }
    }

    // The two axes perpendicular to the arrow being drawn (set by basis()).
    private static float e1x;
    private static float e1y;
    private static float e1z;
    private static float e2x;
    private static float e2y;
    private static float e2z;

    private DawnBowMesh() {
    }

    /**
     * Ribbon along PX/PY/PZ[0..count), always turned towards the camera.
     *
     * @param tipTaper 1 = constant width, less = thinner at both ends
     * @param lift     moves the ribbon this far (blocks) towards the camera, so coplanar layers do not z-fight
     */
    static void ribbon(VertexConsumer vc, Matrix4f m, int count, float camX, float camY, float camZ,
                       float halfWidth, float tipTaper, float lift, int r, int g, int b, float alpha) {
        int last = count - 1;
        for (int i = 0; i < count; i++) {
            int before = Math.max(i - 1, 0);
            int after = Math.min(i + 1, last);
            float tx = PX[after] - PX[before];
            float ty = PY[after] - PY[before];
            float tz = PZ[after] - PZ[before];
            float cx = camX - PX[i];
            float cy = camY - PY[i];
            float cz = camZ - PZ[i];
            float cameraDistance = Math.max(1.0E-4F, Mth.sqrt(cx * cx + cy * cy + cz * cz));

            // side = tangent x direction to the camera
            float sx = ty * cz - tz * cy;
            float sy = tz * cx - tx * cz;
            float sz = tx * cy - ty * cx;
            float sideLength = Mth.sqrt(sx * sx + sy * sy + sz * sz);

            float t = (float) i / last;
            float taper = tipTaper + (1.0F - tipTaper) * Mth.sin(Mth.PI * t);
            float k = sideLength > 1.0E-5F ? halfWidth * taper / sideLength : 0.0F;
            SX[i] = sx * k;
            SY[i] = sy * k;
            SZ[i] = sz * k;

            float towardsCamera = lift / cameraDistance;
            QX[i] = PX[i] + cx * towardsCamera;
            QY[i] = PY[i] + cy * towardsCamera;
            QZ[i] = PZ[i] + cz * towardsCamera;
        }

        int a = alphaByte(alpha);
        for (int i = 0; i < last; i++) {
            ribbonVertex(vc, m, i, -1.0F, r, g, b, a);
            ribbonVertex(vc, m, i, 1.0F, r, g, b, a);
            ribbonVertex(vc, m, i + 1, 1.0F, r, g, b, a);
            ribbonVertex(vc, m, i + 1, -1.0F, r, g, b, a);

            ribbonVertex(vc, m, i + 1, -1.0F, r, g, b, a);
            ribbonVertex(vc, m, i + 1, 1.0F, r, g, b, a);
            ribbonVertex(vc, m, i, 1.0F, r, g, b, a);
            ribbonVertex(vc, m, i, -1.0F, r, g, b, a);
        }
    }

    private static void ribbonVertex(VertexConsumer vc, Matrix4f m, int index, float side, int r, int g, int b, int a) {
        vc.addVertex(m, QX[index] + SX[index] * side, QY[index] + SY[index] * side, QZ[index] + SZ[index] * side)
                .setColor(r, g, b, a);
    }


    /** Total length of the arrow, from the end of the fletching to the tip of the head. */
    static float arrowLength(float power, float scale) {
        return Mth.lerp(power, 1.3F, 3.4F) * scale;
    }

    /** Half width of the arrow head (its barbs). */
    static float headWidth(float power, float scale) {
        return Mth.lerp(power, 0.09F, 0.30F) * scale;
    }

    /**
     * The arrow of light: a thin shaft, a barbed head and four feathers. Head, shaft and feathers are flat shapes
     * on two planes that cross along the shaft, so the arrow is recognisable from every angle. A soft glow
     * (always facing the camera) surrounds the head; its size follows the hit radius of the shot.
     * The tail is at (tx, ty, tz), (dx, dy, dz) must be a unit vector.
     */
    static void arrow(VertexConsumer vc, Matrix4f m, float tx, float ty, float tz, float dx, float dy, float dz,
                      float camX, float camY, float camZ, float power, float scale, float alpha, float pulse) {
        if (!basis(dx, dy, dz)) {
            return;
        }
        float length = arrowLength(power, scale);
        float headW = headWidth(power, scale);
        float shaftR = Mth.lerp(power, 0.015F, 0.045F) * scale;
        float featherW = headW * 0.85F;

        // The head goes from white-blue to light gold with the power.
        int headR = lerpColor(power, 205, 255);
        int headG = lerpColor(power, 232, 232);
        int headB = lerpColor(power, 255, 160);

        for (int plane = 0; plane < 2; plane++) {
            float ex = plane == 0 ? e1x : e2x;
            float ey = plane == 0 ? e1y : e2y;
            float ez = plane == 0 ? e1z : e2z;

            // Shaft.
            planeQuad(vc, m, tx, ty, tz, dx, dy, dz, ex, ey, ez,
                    0.04F * length, -shaftR, 0.7F * alpha,
                    0.04F * length, shaftR, 0.7F * alpha,
                    0.76F * length, shaftR, alpha,
                    0.76F * length, -shaftR, alpha,
                    255, 240, 190);

            // Head: tip, two swept-back barbs and a notch between them.
            planeTri(vc, m, tx, ty, tz, dx, dy, dz, ex, ey, ez,
                    0.64F * length, headW, 0.9F * alpha,
                    length, 0.0F, alpha,
                    0.72F * length, 0.0F, alpha,
                    headR, headG, headB);
            planeTri(vc, m, tx, ty, tz, dx, dy, dz, ex, ey, ez,
                    0.64F * length, -headW, 0.9F * alpha,
                    length, 0.0F, alpha,
                    0.72F * length, 0.0F, alpha,
                    headR, headG, headB);

            // Feathers: one on each side of the plane, swept backwards.
            for (int side = -1; side <= 1; side += 2) {
                float s = side * featherW;
                planeQuad(vc, m, tx, ty, tz, dx, dy, dz, ex, ey, ez,
                        0.26F * length, 0.0F, 0.9F * alpha,
                        0.06F * length, 0.0F, 0.9F * alpha,
                        -0.02F * length, s, 0.4F * alpha,
                        0.16F * length, s, 0.4F * alpha,
                        150, 210, 255);
            }
        }

        // Soft glow around the head.
        float hx = tx + dx * length * 0.84F;
        float hy = ty + dy * length * 0.84F;
        float hz = tz + dz * length * 0.84F;
        float radius = (float) DawnArcStats.radius(power) * 0.8F * scale * pulse;
        glow(vc, m, hx, hy, hz, camX, camY, camZ, radius, 120, 190, 255, 0.30F * alpha);
        glow(vc, m, hx, hy, hz, camX, camY, camZ, radius * 0.45F, 255, 225, 150, 0.50F * alpha);
    }

    /** Round glow facing the camera: bright in the middle, fading to nothing at the rim. */
    static void glow(VertexConsumer vc, Matrix4f m, float x, float y, float z, float camX, float camY, float camZ,
                     float radius, int r, int g, int b, float centerAlpha) {
        float cx = camX - x;
        float cy = camY - y;
        float cz = camZ - z;
        float length = Mth.sqrt(cx * cx + cy * cy + cz * cz);
        if (length < 1.0E-4F) {
            return;
        }
        cx /= length;
        cy /= length;
        cz /= length;

        // s = c x up, u = c x s: two axes in the plane facing the camera.
        float sx = -cz;
        float sz = cx;
        float sLength = Mth.sqrt(sx * sx + sz * sz);
        if (sLength < 1.0E-4F) {
            sx = 1.0F;
            sz = 0.0F;
        } else {
            sx /= sLength;
            sz /= sLength;
        }
        float ux = cy * sz;
        float uy = cz * sx - cx * sz;
        float uz = -cy * sx;

        float innerRadius = radius * 0.45F;
        for (int i = 0; i < GLOW_SEGMENTS; i++) {
            float vx = sx * GLOW_COS[i] + ux * GLOW_SIN[i];
            float vy = uy * GLOW_SIN[i];
            float vz = sz * GLOW_COS[i] + uz * GLOW_SIN[i];
            IN_X[i] = x + vx * innerRadius;
            IN_Y[i] = y + vy * innerRadius;
            IN_Z[i] = z + vz * innerRadius;
            OUT_X[i] = x + vx * radius;
            OUT_Y[i] = y + vy * radius;
            OUT_Z[i] = z + vz * radius;
        }

        float innerAlpha = centerAlpha * 0.4F;
        for (int i = 0; i < GLOW_SEGMENTS; i++) {
            int j = (i + 1) % GLOW_SEGMENTS;
            triangle(vc, m, x, y, z, centerAlpha, IN_X[i], IN_Y[i], IN_Z[i], innerAlpha,
                    IN_X[j], IN_Y[j], IN_Z[j], innerAlpha, r, g, b);
            triangle(vc, m, IN_X[i], IN_Y[i], IN_Z[i], innerAlpha, OUT_X[i], OUT_Y[i], OUT_Z[i], 0.0F,
                    OUT_X[j], OUT_Y[j], OUT_Z[j], 0.0F, r, g, b);
            triangle(vc, m, IN_X[i], IN_Y[i], IN_Z[i], innerAlpha, OUT_X[j], OUT_Y[j], OUT_Z[j], 0.0F,
                    IN_X[j], IN_Y[j], IN_Z[j], innerAlpha, r, g, b);
        }
    }

    /**
     * Camera-facing strip from A to B whose opacity goes from aStart to aEnd (the trail of the arrow).
     *
     * @param lift moves the strip this far (blocks) towards the camera, so layers drawn later stay on top
     */
    static void streak(VertexConsumer vc, Matrix4f m, float ax, float ay, float az, float bx, float by, float bz,
                       float camX, float camY, float camZ, float halfWidth, float lift,
                       int r, int g, int b, float aStart, float aEnd) {
        float dx = bx - ax;
        float dy = by - ay;
        float dz = bz - az;
        float cx = camX - (ax + bx) * 0.5F;
        float cy = camY - (ay + by) * 0.5F;
        float cz = camZ - (az + bz) * 0.5F;
        float cameraDistance = Math.max(1.0E-4F, Mth.sqrt(cx * cx + cy * cy + cz * cz));

        float sx = dy * cz - dz * cy;
        float sy = dz * cx - dx * cz;
        float sz = dx * cy - dy * cx;
        float sideLength = Mth.sqrt(sx * sx + sy * sy + sz * sz);
        if (sideLength < 1.0E-5F) {
            return;
        }
        float k = halfWidth / sideLength;
        sx *= k;
        sy *= k;
        sz *= k;
        float lx = cx / cameraDistance * lift;
        float ly = cy / cameraDistance * lift;
        float lz = cz / cameraDistance * lift;

        int a0 = alphaByte(aStart);
        int a1 = alphaByte(aEnd);
        float x0 = ax + lx;
        float y0 = ay + ly;
        float z0 = az + lz;
        float x1 = bx + lx;
        float y1 = by + ly;
        float z1 = bz + lz;

        vertex(vc, m, x0 - sx, y0 - sy, z0 - sz, r, g, b, a0);
        vertex(vc, m, x0 + sx, y0 + sy, z0 + sz, r, g, b, a0);
        vertex(vc, m, x1 + sx, y1 + sy, z1 + sz, r, g, b, a1);
        vertex(vc, m, x1 - sx, y1 - sy, z1 - sz, r, g, b, a1);

        vertex(vc, m, x1 - sx, y1 - sy, z1 - sz, r, g, b, a1);
        vertex(vc, m, x1 + sx, y1 + sy, z1 + sz, r, g, b, a1);
        vertex(vc, m, x0 + sx, y0 + sy, z0 + sz, r, g, b, a0);
        vertex(vc, m, x0 - sx, y0 - sy, z0 - sz, r, g, b, a0);
    }

    /** Axes e1 (horizontal) and e2 perpendicular to the unit vector d. False if they cannot be built. */
    private static boolean basis(float dx, float dy, float dz) {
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
        e1x = x / length;
        e1y = y / length;
        e1z = z / length;
        // e2 = d x e1
        e2x = dy * e1z - dz * e1y;
        e2y = dz * e1x - dx * e1z;
        e2z = dx * e1y - dy * e1x;
        return true;
    }

    /** Triangle in the plane spanned by d (t) and e (s), with the origin at the tail of the arrow. */
    private static void planeTri(VertexConsumer vc, Matrix4f m, float tx, float ty, float tz,
                                 float dx, float dy, float dz, float ex, float ey, float ez,
                                 float t0, float s0, float a0, float t1, float s1, float a1,
                                 float t2, float s2, float a2, int r, int g, int b) {
        triangle(vc, m,
                tx + dx * t0 + ex * s0, ty + dy * t0 + ey * s0, tz + dz * t0 + ez * s0, a0,
                tx + dx * t1 + ex * s1, ty + dy * t1 + ey * s1, tz + dz * t1 + ez * s1, a1,
                tx + dx * t2 + ex * s2, ty + dy * t2 + ey * s2, tz + dz * t2 + ez * s2, a2,
                r, g, b);
    }

    private static void planeQuad(VertexConsumer vc, Matrix4f m, float tx, float ty, float tz,
                                  float dx, float dy, float dz, float ex, float ey, float ez,
                                  float t0, float s0, float a0, float t1, float s1, float a1,
                                  float t2, float s2, float a2, float t3, float s3, float a3,
                                  int r, int g, int b) {
        planeTri(vc, m, tx, ty, tz, dx, dy, dz, ex, ey, ez, t0, s0, a0, t1, s1, a1, t2, s2, a2, r, g, b);
        planeTri(vc, m, tx, ty, tz, dx, dy, dz, ex, ey, ez, t0, s0, a0, t2, s2, a2, t3, s3, a3, r, g, b);
    }

    private static void triangle(VertexConsumer vc, Matrix4f m,
                                 float ax, float ay, float az, float aa,
                                 float bx, float by, float bz, float ba,
                                 float cx, float cy, float cz, float ca, int r, int g, int b) {
        int a0 = alphaByte(aa);
        int a1 = alphaByte(ba);
        int a2 = alphaByte(ca);
        vertex(vc, m, ax, ay, az, r, g, b, a0);
        vertex(vc, m, bx, by, bz, r, g, b, a1);
        vertex(vc, m, cx, cy, cz, r, g, b, a2);
        vertex(vc, m, cx, cy, cz, r, g, b, a2);

        vertex(vc, m, cx, cy, cz, r, g, b, a2);
        vertex(vc, m, bx, by, bz, r, g, b, a1);
        vertex(vc, m, ax, ay, az, r, g, b, a0);
        vertex(vc, m, ax, ay, az, r, g, b, a0);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, int r, int g, int b, int a) {
        vc.addVertex(m, x, y, z).setColor(r, g, b, a);
    }

    private static int lerpColor(float t, int from, int to) {
        return (int) (from + (to - from) * t);
    }

    private static int alphaByte(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}