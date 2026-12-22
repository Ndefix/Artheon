package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.dawn.DawnArcGeometry;
import com.ndefix.artheon.dawn.DawnArcStats;
import com.ndefix.artheon.dawn.DawnBowEntity;
import com.ndefix.artheon.dawn.DawnBowState;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Draws the bow of light floating in front of its owner, in a blocky vanilla style: a stave made of small textured
 * cubes (it bulges in pixel-art steps and flexes with the charge), a thin string that is pulled back, and a small
 * copy of the pixel arrow on the string with a turning glow cube around its head. Everything is computed from the
 * owner's interpolated pose (not from the entity position, which only follows the owner every other tick), so the
 * bow does not lag.
 */
public class DawnBowRenderer extends EntityRenderer<DawnBowEntity> {

    private static final ResourceLocation BOW_TEXTURE = Constants.id("textures/entity/dawn_bow.png");
    private static final ResourceLocation ARROW_TEXTURE = Constants.id("textures/entity/dawn_arrow.png");

    /** The stave is STAVE_STEPS + 1 cubes along its height. */
    private static final int STAVE_STEPS = 10;
    private static final float HALF_HEIGHT = 0.5F;
    private static final float BULGE_MIN = 0.24F;
    private static final float BULGE_MAX = 0.34F;
    /** Edge of one limb cube, and the step the bulge snaps to: gives the pixel-art staircase. */
    private static final float LIMB_SIZE = 0.11F;
    private static final float LIMB_STEP = 0.055F;
    private static final float LIMB_HALF_WIDTH = 0.035F;
    private static final float STRING_HALF = 0.012F;
    /** The arrow on the string is a small copy of the flying one; it grows to full size right after the shot. */
    private static final float PREVIEW_SCALE = 0.4F;

    // Frame of the bow in the space of the entity position (render thread only): center and the three axes.
    private float cx;
    private float cy;
    private float cz;
    private float rx;
    private float ry;
    private float rz;
    private float ux;
    private float uy;
    private float uz;
    private float fx;
    private float fy;
    private float fz;

    public DawnBowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(DawnBowEntity entity) {
        return BOW_TEXTURE;
    }

    @Override
    public void render(DawnBowEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        UUID ownerId = entity.getOwnerId();
        Player owner = ownerId == null ? null : entity.level().getPlayerByUUID(ownerId);
        float visibility = easeOut(entity.getAppearProgress(partialTick)) * (1.0F - entity.getEndProgress(partialTick));
        if (owner != null && visibility > 0.01F) {
            draw(entity, owner, partialTick, poseStack, bufferSource, visibility);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void draw(DawnBowEntity entity, Player owner, float partialTick, PoseStack poseStack,
                      MultiBufferSource bufferSource, float visibility) {
        DawnArcGeometry.Frame frame = DawnArcGeometry.frame(owner, partialTick);
        // The poseStack origin is the entity position (the dispatcher already subtracted the camera).
        Vec3 origin = entity.getPosition(partialTick);
        cx = (float) (frame.center().x - origin.x);
        cy = (float) (frame.center().y - origin.y);
        cz = (float) (frame.center().z - origin.z);
        rx = (float) frame.right().x;
        ry = (float) frame.right().y;
        rz = (float) frame.right().z;
        ux = (float) frame.up().x;
        uy = (float) frame.up().y;
        uz = (float) frame.up().z;
        fx = (float) frame.look().x;
        fy = (float) frame.look().y;
        fz = (float) frame.look().z;

        float time = entity.tickCount + partialTick;
        float charge = entity.getChargeFraction(partialTick);
        boolean fired = entity.getState() == DawnBowState.FIRED;
        float scale = 0.6F + 0.4F * easeOut(entity.getAppearProgress(partialTick));
        // After the shot the string springs back to its rest position.
        float snap = fired ? Mth.clamp(entity.getEndProgress(partialTick) * 6.0F, 0.0F, 1.0F) : 0.0F;
        float draw = DawnArcGeometry.drawDistance(charge) * scale * (1.0F - snap);
        if (charge >= 1.0F && !fired) {
            draw += 0.012F * Mth.sin(time * 2.4F);
        }
        float halfHeight = HALF_HEIGHT * scale;
        float bulge = Mth.lerp(charge, BULGE_MIN, BULGE_MAX) * scale;
        int alpha = Mth.clamp((int) (255.0F * visibility), 0, 255);

        PoseStack.Pose pose = poseStack.last();
        VertexConsumer solid = bufferSource.getBuffer(RenderType.entityTranslucent(BOW_TEXTURE));
        drawStave(solid, pose, halfHeight, bulge, scale, alpha);
        drawString(solid, pose, halfHeight, draw, scale, alpha);

        if (!fired) {
            float previewScale = PREVIEW_SCALE * scale;
            float tailX = cx - fx * draw;
            float tailY = cy - fy * draw;
            float tailZ = cz - fz * draw;
            float length = DawnBowMesh.arrowLength(charge, previewScale);
            VertexConsumer sprite = bufferSource.getBuffer(RenderType.entityTranslucent(ARROW_TEXTURE));
            DawnBowMesh.arrowSprite(sprite, pose, tailX, tailY, tailZ, fx, fy, fz, length, alpha);
            drawHalo(poseStack, bufferSource, tailX + fx * length * 0.85F, tailY + fy * length * 0.85F,
                    tailZ + fz * length * 0.85F, charge, previewScale, time, visibility);
        }
    }

    /** The limbs: cubes along the height whose depth follows a parabola, snapped to LIMB_STEP (pixel-art steps). */
    private void drawStave(VertexConsumer vc, PoseStack.Pose pose, float halfHeight, float bulge, float scale,
                           int alpha) {
        DawnBowMesh.setAxes(rx, ry, rz, ux, uy, uz, fx, fy, fz);
        float half = LIMB_SIZE * 0.5F * scale;
        float step = LIMB_STEP * scale;
        for (int i = 0; i <= STAVE_STEPS; i++) {
            float t = -1.0F + 2.0F * i / STAVE_STEPS;
            float y = t * halfHeight;
            float z = Math.round(bulge * (1.0F - t * t) / step) * step;
            int cell;
            if (i == 0 || i == STAVE_STEPS) {
                cell = DawnBowMesh.WHITE;
            } else if (Math.abs(i - STAVE_STEPS / 2) <= 1) {
                cell = DawnBowMesh.GRIP;
            } else {
                cell = (i & 1) == 0 ? DawnBowMesh.GOLD : DawnBowMesh.GOLD_DARK;
            }
            DawnBowMesh.box(vc, pose, cx + ux * y + fx * z, cy + uy * y + fy * z, cz + uz * y + fz * z,
                    LIMB_HALF_WIDTH * scale, half, half, cell, alpha);
        }
        // A bright gem in front of the grip.
        float gem = 0.03F * scale;
        float gemZ = bulge + half + gem;
        DawnBowMesh.box(vc, pose, cx + fx * gemZ, cy + fy * gemZ, cz + fz * gemZ, gem, gem, gem,
                DawnBowMesh.WHITE, alpha);
    }

    /** Tip - nock - tip: two thin beams and a small knot on the nock. */
    private void drawString(VertexConsumer vc, PoseStack.Pose pose, float halfHeight, float draw, float scale,
                            int alpha) {
        float topX = cx + ux * halfHeight;
        float topY = cy + uy * halfHeight;
        float topZ = cz + uz * halfHeight;
        float bottomX = cx - ux * halfHeight;
        float bottomY = cy - uy * halfHeight;
        float bottomZ = cz - uz * halfHeight;
        float nockX = cx - fx * draw;
        float nockY = cy - fy * draw;
        float nockZ = cz - fz * draw;

        float thickness = STRING_HALF * scale;
        DawnBowMesh.beam(vc, pose, topX, topY, topZ, nockX, nockY, nockZ, thickness, DawnBowMesh.BLUE, alpha);
        DawnBowMesh.beam(vc, pose, nockX, nockY, nockZ, bottomX, bottomY, bottomZ, thickness, DawnBowMesh.BLUE, alpha);

        DawnBowMesh.setAxes(rx, ry, rz, ux, uy, uz, fx, fy, fz);
        float knot = 0.022F * scale;
        DawnBowMesh.box(vc, pose, nockX, nockY, nockZ, knot, knot, knot, DawnBowMesh.WHITE, alpha);
    }

    /** Two nested cubes turning around the arrow head, additive like the halo of the singularity. */
    private void drawHalo(PoseStack poseStack, MultiBufferSource bufferSource, float x, float y, float z,
                          float power, float scale, float time, float visibility) {
        float half = (float) DawnArcStats.radius(power) * 0.5F * scale;
        VertexConsumer glow = bufferSource.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(x, y, z);
        poseStack.mulPose(Axis.YP.rotation(time * 0.08F));
        poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
        CubeMesh.colored(glow, poseStack.last().pose(), half, 130, 200, 255, alphaByte(0.16F * visibility));
        CubeMesh.colored(glow, poseStack.last().pose(), half * 0.55F, 255, 225, 150, alphaByte(0.30F * visibility));
        poseStack.popPose();
    }

    private static float easeOut(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv;
    }

    private static int alphaByte(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}