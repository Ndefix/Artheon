package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.dawn.DawnArcStats;
import com.ndefix.artheon.dawn.DawnArrowEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the arrow of light like a vanilla arrow: a pixel sprite on two crossing planes (size follows the power),
 * a turning glow cube around the head and a short trail of small cubes. The direction is the entity's velocity.
 */
public class DawnArrowRenderer extends EntityRenderer<DawnArrowEntity> {

    private static final ResourceLocation ARROW_TEXTURE = Constants.id("textures/entity/dawn_arrow.png");

    /** The arrow grows from the size of the arrow on the bow to full size during this many ticks. */
    private static final float LAUNCH_TICKS = 4.0F;
    private static final int TRAIL_CUBES = 4;

    public DawnArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(DawnArrowEntity entity) {
        return ARROW_TEXTURE;
    }

    @Override
    public void render(DawnArrowEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        Vec3 motion = entity.getDeltaMovement();
        double speed = motion.length();
        if (speed > 1.0E-3) {
            float dx = (float) (motion.x / speed);
            float dy = (float) (motion.y / speed);
            float dz = (float) (motion.z / speed);
            float power = entity.getPower();
            float time = entity.tickCount + partialTick;
            float launch = Mth.clamp(time / LAUNCH_TICKS, 0.0F, 1.0F);
            float scale = 0.4F + 0.6F * (1.0F - (1.0F - launch) * (1.0F - launch));

            // The entity position is close to the middle of the head, so the arrow extends mostly backwards.
            float length = DawnBowMesh.arrowLength(power, scale);
            float tailX = -dx * length * 0.8F;
            float tailY = -dy * length * 0.8F;
            float tailZ = -dz * length * 0.8F;

            VertexConsumer sprite = bufferSource.getBuffer(RenderType.entityTranslucent(ARROW_TEXTURE));
            DawnBowMesh.arrowSprite(sprite, poseStack.last(), tailX, tailY, tailZ, dx, dy, dz, length, 255);

            drawGlow(poseStack, bufferSource, dx, dy, dz, tailX, tailY, tailZ, length, power, scale, time);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    /** Glow cubes around the head and a trail of cubes that get smaller and fainter behind the fletching. */
    private void drawGlow(PoseStack poseStack, MultiBufferSource bufferSource, float dx, float dy, float dz,
                          float tailX, float tailY, float tailZ, float length, float power, float scale, float time) {
        float radius = (float) DawnArcStats.radius(power) * scale;
        VertexConsumer glow = bufferSource.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        poseStack.translate(tailX + dx * length * 0.85F, tailY + dy * length * 0.85F, tailZ + dz * length * 0.85F);
        poseStack.mulPose(Axis.YP.rotation(time * 0.12F));
        poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
        float half = radius * 0.5F;
        CubeMesh.colored(glow, poseStack.last().pose(), half, 130, 200, 255, 40);
        CubeMesh.colored(glow, poseStack.last().pose(), half * 0.55F, 255, 225, 150, 80);
        poseStack.popPose();

        for (int k = 1; k <= TRAIL_CUBES; k++) {
            float distance = (0.2F + 0.3F * k) * scale * (1.0F + power);
            float fade = 1.0F - k / (float) (TRAIL_CUBES + 1);
            poseStack.pushPose();
            poseStack.translate(tailX - dx * distance, tailY - dy * distance, tailZ - dz * distance);
            poseStack.mulPose(Axis.YP.rotation(time * 0.2F + k));
            poseStack.mulPose(Axis.XP.rotationDegrees(45.0F));
            CubeMesh.colored(glow, poseStack.last().pose(), radius * 0.22F * fade, 160, 215, 255,
                    Mth.clamp((int) (110.0F * fade), 0, 255));
            poseStack.popPose();
        }
    }
}