package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/** Procedural geometry for the singularity. The sphere's unit vertices are computed once. */
final class SingularityMesh {

    private static final int LAT = 10;
    private static final int LON = 16;
    private static final int RING_SEGMENTS = 40;

    private static final float[] SX = new float[(LAT + 1) * (LON + 1)];
    private static final float[] SY = new float[(LAT + 1) * (LON + 1)];
    private static final float[] SZ = new float[(LAT + 1) * (LON + 1)];

    static {
        for (int i = 0; i <= LAT; i++) {
            float phi = (float) Math.PI * i / LAT;
            float y = Mth.cos(phi);
            float ringRadius = Mth.sin(phi);
            for (int j = 0; j <= LON; j++) {
                float theta = (float) (Math.PI * 2.0) * j / LON;
                int index = i * (LON + 1) + j;
                SX[index] = ringRadius * Mth.cos(theta);
                SY[index] = y;
                SZ[index] = ringRadius * Mth.sin(theta);
            }
        }
    }

    private SingularityMesh() {
    }

    static void sphere(VertexConsumer vc, Matrix4f m, float radius, int r, int g, int b, int a, boolean doubleSided) {
        for (int i = 0; i < LAT; i++) {
            for (int j = 0; j < LON; j++) {
                int i0 = i * (LON + 1) + j;
                int i1 = i0 + 1;
                int i2 = (i + 1) * (LON + 1) + j + 1;
                int i3 = (i + 1) * (LON + 1) + j;
                sphereVertex(vc, m, radius, i0, r, g, b, a);
                sphereVertex(vc, m, radius, i3, r, g, b, a);
                sphereVertex(vc, m, radius, i2, r, g, b, a);
                sphereVertex(vc, m, radius, i1, r, g, b, a);
                if (doubleSided) {
                    sphereVertex(vc, m, radius, i0, r, g, b, a);
                    sphereVertex(vc, m, radius, i1, r, g, b, a);
                    sphereVertex(vc, m, radius, i2, r, g, b, a);
                    sphereVertex(vc, m, radius, i3, r, g, b, a);
                }
            }
        }
    }

    private static void sphereVertex(VertexConsumer vc, Matrix4f m, float radius, int index, int r, int g, int b, int a) {
        vc.addVertex(m, SX[index] * radius, SY[index] * radius, SZ[index] * radius).setColor(r, g, b, a);
    }

    /**
     * Flat annulus, tilted around X and then spun around Y. Alpha fades from innerAlpha to outerAlpha.
     * With arms > 0 the alpha also varies along the circle, which reads as rotating spiral arms.
     */
    static void ring(VertexConsumer vc, Matrix4f m, float inner, float outer, float tilt, float spin,
                     int r, int g, int b, float innerAlpha, float outerAlpha, int arms, float armPhase) {
        float cosT = Mth.cos(tilt);
        float sinT = Mth.sin(tilt);
        float cosS = Mth.cos(spin);
        float sinS = Mth.sin(spin);

        for (int k = 0; k < RING_SEGMENTS; k++) {
            float theta0 = (float) (Math.PI * 2.0) * k / RING_SEGMENTS;
            float theta1 = (float) (Math.PI * 2.0) * (k + 1) / RING_SEGMENTS;
            float arm0 = armFactor(theta0, arms, armPhase);
            float arm1 = armFactor(theta1, arms, armPhase);
            int in0 = alpha(innerAlpha * arm0);
            int out0 = alpha(outerAlpha * arm0);
            int in1 = alpha(innerAlpha * arm1);
            int out1 = alpha(outerAlpha * arm1);

            // Both windings, because the additive render type culls back faces.
            ringVertex(vc, m, inner, theta0, cosT, sinT, cosS, sinS, r, g, b, in0);
            ringVertex(vc, m, outer, theta0, cosT, sinT, cosS, sinS, r, g, b, out0);
            ringVertex(vc, m, outer, theta1, cosT, sinT, cosS, sinS, r, g, b, out1);
            ringVertex(vc, m, inner, theta1, cosT, sinT, cosS, sinS, r, g, b, in1);

            ringVertex(vc, m, inner, theta1, cosT, sinT, cosS, sinS, r, g, b, in1);
            ringVertex(vc, m, outer, theta1, cosT, sinT, cosS, sinS, r, g, b, out1);
            ringVertex(vc, m, outer, theta0, cosT, sinT, cosS, sinS, r, g, b, out0);
            ringVertex(vc, m, inner, theta0, cosT, sinT, cosS, sinS, r, g, b, in0);
        }
    }

    private static float armFactor(float theta, int arms, float armPhase) {
        if (arms <= 0) {
            return 1.0F;
        }
        return 0.4F + 0.6F * (0.5F + 0.5F * Mth.sin(arms * theta + armPhase));
    }

    private static void ringVertex(VertexConsumer vc, Matrix4f m, float radius, float theta,
                                   float cosT, float sinT, float cosS, float sinS, int r, int g, int b, int a) {
        float x = radius * Mth.cos(theta);
        float z = radius * Mth.sin(theta);
        float y1 = -z * sinT;
        float z1 = z * cosT;
        float x2 = x * cosS + z1 * sinS;
        float z2 = -x * sinS + z1 * cosS;
        vc.addVertex(m, x2, y1, z2).setColor(r, g, b, a);
    }

    private static int alpha(float value) {
        return Math.max(0, Math.min(255, (int) (value * 255.0F)));
    }
}