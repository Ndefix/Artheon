package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.Random;

/**
 * Procedural lightning: a jagged polyline from the origin to an offset, drawn as camera-facing ribbons in three layers
 * (violet glow, blue body, white core) plus a few short forks. For RenderType#lightning (position + colour, quads).
 * The shape depends only on the seed, so it is stable between frames and changes when the caller changes the seed.
 * Uses static scratch arrays and a static Random: render thread only, no allocation per frame.
 */
final class LightningBoltMesh {

    private static final int MAX_POINTS = 40;
    private static final int FORK_POINTS = 4;

    /** Layers from the outer glow to the white core. */
    private static final float[] LAYER_WIDTH = {0.22F, 0.10F, 0.04F};
    private static final float[] LAYER_ALPHA = {0.30F, 0.70F, 1.0F};
    private static final int[][] LAYER_COLOR = {{120, 90, 255}, {130, 175, 255}, {255, 255, 255}};
    /** Every inner layer is moved this much (blocks) towards the camera, so the coplanar layers do not z-fight. */
    private static final float LAYER_LIFT = 0.015F;

    private static final Random RANDOM = new Random();

    private static final float[] PX = new float[MAX_POINTS];
    private static final float[] PY = new float[MAX_POINTS];
    private static final float[] PZ = new float[MAX_POINTS];
    private static final float[] FX = new float[FORK_POINTS];
    private static final float[] FY = new float[FORK_POINTS];
    private static final float[] FZ = new float[FORK_POINTS];

    private static final float[] QX = new float[MAX_POINTS];
    private static final float[] QY = new float[MAX_POINTS];
    private static final float[] QZ = new float[MAX_POINTS];
    private static final float[] SX = new float[MAX_POINTS];
    private static final float[] SY = new float[MAX_POINTS];
    private static final float[] SZ = new float[MAX_POINTS];
    private static final float[] AL = new float[MAX_POINTS];

    private LightningBoltMesh() {
    }

    /**
     * @param dx,dy,dz   end of the bolt relative to the origin of the matrix
     * @param camX,camY,camZ camera position in the same space (ribbons turn towards it)
     * @param width      1.0 = normal thickness
     * @param startAlpha opacity of the start of the bolt (0 = fades in from nothing, 1 = full)
     * @param alpha      overall opacity 0..1
     */
    static void draw(VertexConsumer vc, Matrix4f m, float dx, float dy, float dz,
                     float camX, float camY, float camZ, long seed, float width, float startAlpha, float alpha) {
        float length = Mth.sqrt(dx * dx + dy * dy + dz * dz);
        if (length < 0.2F || alpha < 0.01F) {
            return;
        }
        RANDOM.setSeed(seed);

        // Orthonormal basis: n along the bolt, u and v across it (u = n x h, h is the up axis or X when n is vertical).
        float nx = dx / length;
        float ny = dy / length;
        float nz = dz / length;
        float hx = 0.0F;
        float hy = 1.0F;
        if (Math.abs(ny) > 0.95F) {
            hx = 1.0F;
            hy = 0.0F;
        }
        float ux = -nz * hy;
        float uy = nz * hx;
        float uz = nx * hy - ny * hx;
        float ulen = Mth.sqrt(ux * ux + uy * uy + uz * uz);
        ux /= ulen;
        uy /= ulen;
        uz /= ulen;
        float vx = ny * uz - nz * uy;
        float vy = nz * ux - nx * uz;
        float vz = nx * uy - ny * ux;

        int segments = Mth.clamp(Math.round(length / 0.8F), 4, MAX_POINTS - 1);
        float amplitude = Math.min(0.9F, 0.15F + length * 0.04F);

        PX[0] = 0.0F;
        PY[0] = 0.0F;
        PZ[0] = 0.0F;
        for (int i = 1; i < segments; i++) {
            float t = (float) i / segments;
            float envelope = Mth.sin((float) Math.PI * t);
            float a = (RANDOM.nextFloat() * 2.0F - 1.0F) * amplitude * envelope;
            float b = (RANDOM.nextFloat() * 2.0F - 1.0F) * amplitude * envelope;
            PX[i] = dx * t + ux * a + vx * b;
            PY[i] = dy * t + uy * a + vy * b;
            PZ[i] = dz * t + uz * a + vz * b;
        }
        PX[segments] = dx;
        PY[segments] = dy;
        PZ[segments] = dz;
        layers(vc, m, PX, PY, PZ, segments + 1, camX, camY, camZ, width, 1.0F, startAlpha, 1.0F, alpha);

        // Two or three short forks that fade out.
        if (segments >= 4) {
            int forks = 2 + RANDOM.nextInt(2);
            for (int f = 0; f < forks; f++) {
                int from = 1 + RANDOM.nextInt(segments - 1);
                float forkLength = 0.9F + RANDOM.nextFloat() * 1.4F;
                float angle = RANDOM.nextFloat() * Mth.TWO_PI;
                float sideX = ux * Mth.cos(angle) + vx * Mth.sin(angle);
                float sideY = uy * Mth.cos(angle) + vy * Mth.sin(angle);
                float sideZ = uz * Mth.cos(angle) + vz * Mth.sin(angle);
                float dirX = nx * 0.45F + sideX * 0.9F;
                float dirY = ny * 0.45F + sideY * 0.9F;
                float dirZ = nz * 0.45F + sideZ * 0.9F;

                for (int k = 0; k < FORK_POINTS; k++) {
                    float t = (float) k / (FORK_POINTS - 1);
                    float jitter = k == 0 ? 0.0F : 0.12F;
                    FX[k] = PX[from] + dirX * forkLength * t + (RANDOM.nextFloat() - 0.5F) * jitter;
                    FY[k] = PY[from] + dirY * forkLength * t + (RANDOM.nextFloat() - 0.5F) * jitter;
                    FZ[k] = PZ[from] + dirZ * forkLength * t + (RANDOM.nextFloat() - 0.5F) * jitter;
                }
                float forkStart = Mth.lerp((float) from / segments, startAlpha, 1.0F);
                layers(vc, m, FX, FY, FZ, FORK_POINTS, camX, camY, camZ, width * 0.5F, 0.7F, forkStart, 0.0F, alpha);
            }
        }
    }

    private static void layers(VertexConsumer vc, Matrix4f m, float[] x, float[] y, float[] z, int count,
                               float camX, float camY, float camZ, float width, float alphaScale,
                               float alphaStart, float alphaEnd, float alpha) {
        for (int layer = 0; layer < LAYER_WIDTH.length; layer++) {
            int[] color = LAYER_COLOR[layer];
            ribbon(vc, m, x, y, z, count, camX, camY, camZ, LAYER_WIDTH[layer] * width, layer * LAYER_LIFT,
                    color[0], color[1], color[2], LAYER_ALPHA[layer] * alphaScale * alpha, alphaStart, alphaEnd);
        }
    }

    /**
     * One ribbon along the polyline. The side vector is computed per point (not per segment), so neighbouring
     * quads share their edge and the ribbon has no gaps at the bends. Both windings are written.
     */
    private static void ribbon(VertexConsumer vc, Matrix4f m, float[] px, float[] py, float[] pz, int count,
                               float camX, float camY, float camZ, float halfWidth, float lift,
                               int r, int g, int b, float alpha, float alphaStart, float alphaEnd) {
        int last = count - 1;
        for (int i = 0; i < count; i++) {
            int before = Math.max(i - 1, 0);
            int after = Math.min(i + 1, last);
            float tx = px[after] - px[before];
            float ty = py[after] - py[before];
            float tz = pz[after] - pz[before];
            float cx = camX - px[i];
            float cy = camY - py[i];
            float cz = camZ - pz[i];
            float cameraDistance = Math.max(1.0E-4F, Mth.sqrt(cx * cx + cy * cy + cz * cz));

            // side = tangent x direction to the camera
            float sx = ty * cz - tz * cy;
            float sy = tz * cx - tx * cz;
            float sz = tx * cy - ty * cx;
            float sideLength = Mth.sqrt(sx * sx + sy * sy + sz * sz);

            float t = (float) i / last;
            float taper = 0.4F + 0.6F * Mth.sin((float) Math.PI * t);
            float k = sideLength > 1.0E-5F ? halfWidth * taper / sideLength : 0.0F;
            SX[i] = sx * k;
            SY[i] = sy * k;
            SZ[i] = sz * k;

            float towardsCamera = lift / cameraDistance;
            QX[i] = px[i] + cx * towardsCamera;
            QY[i] = py[i] + cy * towardsCamera;
            QZ[i] = pz[i] + cz * towardsCamera;
            AL[i] = alpha * Mth.lerp(t, alphaStart, alphaEnd);
        }

        for (int i = 0; i < last; i++) {
            int a0 = alphaByte(AL[i]);
            int a1 = alphaByte(AL[i + 1]);
            vertex(vc, m, i, -1.0F, r, g, b, a0);
            vertex(vc, m, i, 1.0F, r, g, b, a0);
            vertex(vc, m, i + 1, 1.0F, r, g, b, a1);
            vertex(vc, m, i + 1, -1.0F, r, g, b, a1);

            vertex(vc, m, i + 1, -1.0F, r, g, b, a1);
            vertex(vc, m, i + 1, 1.0F, r, g, b, a1);
            vertex(vc, m, i, 1.0F, r, g, b, a0);
            vertex(vc, m, i, -1.0F, r, g, b, a0);
        }
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, int index, float side, int r, int g, int b, int a) {
        vc.addVertex(m, QX[index] + SX[index] * side, QY[index] + SY[index] * side, QZ[index] + SZ[index] * side)
                .setColor(r, g, b, a);
    }

    private static int alphaByte(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}
