package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.dawn.DawnArcGeometry;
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
import org.joml.Matrix4f;

import java.util.UUID;

/**
 * Draws the bow of light floating in front of its owner: a golden stave with a blue glow, a light string that is
 * pulled back with the charge, and the glowing bolt on the string that grows with the charge. Everything is
 * computed from the owner's interpolated pose (not from the entity position, which only follows the owner every
 * other tick), so the bow does not lag. Untextured additive geometry (RenderType#lightning), no custom shaders.
 */
public class DawnBowRenderer extends EntityRenderer<DawnBowEntity> {

    /** Required by EntityRenderer, never sampled: this renderer draws untextured geometry only. */
    private static final ResourceLocation UNUSED_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static final int STAVE_SEGMENTS = 16;
    private static final float HALF_HEIGHT = 0.5F;
    private static final float BULGE_MIN = 0.24F;
    private static final float BULGE_MAX = 0.34F;
    /** The bolt on the string is a small copy of the arrow; the arrow grows to full size right after the shot. */
    private static final float PREVIEW_SCALE = 0.4F;
    /** Distance (blocks) between ribbon layers towards the camera. */
    private static final float LAYER_LIFT = 0.012F;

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
        return UNUSED_TEXTURE;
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
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition();
        float camX = (float) (camera.x - origin.x);
        float camY = (float) (camera.y - origin.y);
        float camZ = (float) (camera.z - origin.z);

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
        float alpha = visibility * (0.88F + 0.12F * Mth.sin(time * 0.2F));

        Matrix4f m = poseStack.last().pose();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());

        drawStave(vc, m, camX, camY, camZ, halfHeight, bulge, scale, alpha);
        drawString(vc, m, camX, camY, camZ, halfHeight, draw, scale, alpha);

        if (!fired) {
            // A small copy of the arrow rests on the string and points forwards. Its tail is the nock.
            float pulse = 1.0F + 0.08F * Mth.sin(time * 0.6F);
            DawnBowMesh.arrow(vc, m, cx - fx * draw, cy - fy * draw, cz - fz * draw, fx, fy, fz,
                    camX, camY, camZ, charge, PREVIEW_SCALE * scale, alpha, pulse);
        }

        // A small gem in the grip.
        poseStack.pushPose();
        poseStack.translate(cx + fx * bulge, cy + fy * bulge, cz + fz * bulge);
        poseStack.mulPose(Axis.YP.rotation(time * 0.12F));
        CubeMesh.colored(vc, poseStack.last().pose(), 0.035F * scale, 255, 255, 255, alphaByte(0.9F * alpha));
        poseStack.popPose();
    }

    /** The limbs: a parabola bulging towards the target, in three layers (blue glow, gold, white core). */
    private void drawStave(VertexConsumer vc, Matrix4f m, float camX, float camY, float camZ,
                           float halfHeight, float bulge, float scale, float alpha) {
        for (int i = 0; i <= STAVE_SEGMENTS; i++) {
            float t = -1.0F + 2.0F * i / STAVE_SEGMENTS;
            place(i, 0.0F, t * halfHeight, bulge * (1.0F - t * t));
        }
        int count = STAVE_SEGMENTS + 1;
        DawnBowMesh.ribbon(vc, m, count, camX, camY, camZ, 0.065F * scale, 0.35F, 0.0F, 120, 190, 255, 0.30F * alpha);
        DawnBowMesh.ribbon(vc, m, count, camX, camY, camZ, 0.034F * scale, 0.35F, LAYER_LIFT, 255, 214, 110, 0.80F * alpha);
        DawnBowMesh.ribbon(vc, m, count, camX, camY, camZ, 0.014F * scale, 0.35F, 2.0F * LAYER_LIFT, 255, 255, 255, alpha);
    }

    /** Tip - nock - tip. The nock is pulled back by the draw distance. */
    private void drawString(VertexConsumer vc, Matrix4f m, float camX, float camY, float camZ,
                            float halfHeight, float draw, float scale, float alpha) {
        place(0, 0.0F, halfHeight, 0.0F);
        place(1, 0.0F, 0.0F, -draw);
        place(2, 0.0F, -halfHeight, 0.0F);
        DawnBowMesh.ribbon(vc, m, 3, camX, camY, camZ, 0.016F * scale, 1.0F, 0.0F, 170, 220, 255, 0.55F * alpha);
        DawnBowMesh.ribbon(vc, m, 3, camX, camY, camZ, 0.007F * scale, 1.0F, LAYER_LIFT, 255, 255, 255, 0.95F * alpha);
    }

    /** Point in the bow's own frame (x right, y up, z forward) to the scratch polyline. */
    private void place(int index, float x, float y, float z) {
        DawnBowMesh.PX[index] = cx + rx * x + ux * y + fx * z;
        DawnBowMesh.PY[index] = cy + ry * x + uy * y + fy * z;
        DawnBowMesh.PZ[index] = cz + rz * x + uz * y + fz * z;
    }

    private static float easeOut(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv;
    }

    private static int alphaByte(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}