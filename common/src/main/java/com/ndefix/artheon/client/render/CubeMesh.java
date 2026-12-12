package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Matrix4f;

/**
 * Axis-aligned cube centered on the origin (edge = 2 * half). Every face is listed counter-clockwise
 * when seen from outside. Rotation is done by the caller through the PoseStack.
 */
final class CubeMesh {

    /** Per face: normal (3), u axis (3), v axis (3), with u x v = normal. */
    private static final int[][] FACES = {
            {0, 1, 0, 1, 0, 0, 0, 0, -1},
            {0, -1, 0, 1, 0, 0, 0, 0, 1},
            {1, 0, 0, 0, 1, 0, 0, 0, 1},
            {-1, 0, 0, 0, 0, 1, 0, 1, 0},
            {0, 0, 1, 1, 0, 0, 0, 1, 0},
            {0, 0, -1, 0, 1, 0, 1, 0, 0}
    };
    private static final int[][] CORNERS = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
    private static final float[][] CORNER_UV = {{0.0F, 1.0F}, {1.0F, 1.0F}, {1.0F, 0.0F}, {0.0F, 0.0F}};

    private CubeMesh() {
    }

    /**
     * Position-only vertices (format of RenderType#endPortal). Both windings are written, so the result does not
     * depend on face culling.
     */
    static void positionOnly(VertexConsumer vc, Matrix4f m, float half) {
        for (int[] face : FACES) {
            for (int c = 0; c < 4; c++) {
                vc.addVertex(m, x(face, CORNERS[c], half), y(face, CORNERS[c], half), z(face, CORNERS[c], half));
            }
            for (int c = 3; c >= 0; c--) {
                vc.addVertex(m, x(face, CORNERS[c], half), y(face, CORNERS[c], half), z(face, CORNERS[c], half));
            }
        }
    }

    /** Flat colour (format of RenderType#lightning), both windings. */
    static void colored(VertexConsumer vc, Matrix4f m, float half, int r, int g, int b, int a) {
        for (int[] face : FACES) {
            for (int c = 0; c < 4; c++) {
                vc.addVertex(m, x(face, CORNERS[c], half), y(face, CORNERS[c], half), z(face, CORNERS[c], half))
                        .setColor(r, g, b, a);
            }
            for (int c = 3; c >= 0; c--) {
                vc.addVertex(m, x(face, CORNERS[c], half), y(face, CORNERS[c], half), z(face, CORNERS[c], half))
                        .setColor(r, g, b, a);
            }
        }
    }

    /** Full-bright textured cube (entity vertex format); the whole texture is mapped onto every face. */
    static void textured(VertexConsumer vc, PoseStack.Pose pose, float half, int r, int g, int b, int a) {
        for (int[] face : FACES) {
            for (int c = 0; c < 4; c++) {
                vc.addVertex(pose, x(face, CORNERS[c], half), y(face, CORNERS[c], half), z(face, CORNERS[c], half))
                        .setColor(r, g, b, a)
                        .setUv(CORNER_UV[c][0], CORNER_UV[c][1])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(LightTexture.FULL_BRIGHT)
                        .setNormal(pose, face[0], face[1], face[2]);
            }
        }
    }

    private static float x(int[] face, int[] corner, float half) {
        return half * (face[0] + corner[0] * face[3] + corner[1] * face[6]);
    }

    private static float y(int[] face, int[] corner, float half) {
        return half * (face[1] + corner[0] * face[4] + corner[1] * face[7]);
    }

    private static float z(int[] face, int[] corner, float half) {
        return half * (face[2] + corner[0] * face[5] + corner[1] * face[8]);
    }
}