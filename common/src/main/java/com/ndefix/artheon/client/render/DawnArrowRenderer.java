package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.dawn.DawnArrowEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws the arrow of light (shaft, barbed head, feathers, soft glow; size follows the power) and a thin fading
 * trail. The direction is the entity's velocity. Untextured additive geometry (RenderType#lightning).
 */
public class DawnArrowRenderer extends EntityRenderer<DawnArrowEntity> {

    /** Required by EntityRenderer, never sampled: this renderer draws untextured geometry only. */
    private static final ResourceLocation UNUSED_TEXTURE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    /** The arrow grows from the size of the arrow on the bow to full size during this many ticks. */
    private static final float LAUNCH_TICKS = 4.0F;
    private static final float LAYER_LIFT = 0.012F;

    public DawnArrowRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(DawnArrowEntity entity) {
        return UNUSED_TEXTURE;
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
            float pulse = 1.0F + 0.05F * Mth.sin(time * 0.9F);

            // The poseStack origin is the entity position (the dispatcher already subtracted the camera).
            Vec3 camera = this.entityRenderDispatcher.camera.getPosition();
            Vec3 position = entity.getPosition(partialTick);
            float camX = (float) (camera.x - position.x);
            float camY = (float) (camera.y - position.y);
            float camZ = (float) (camera.z - position.z);

            VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());
            Matrix4f m = poseStack.last().pose();

            // The entity position is close to the middle of the head, so the arrow extends mostly backwards.
            float length = DawnBowMesh.arrowLength(power, scale);
            float tailX = -dx * length * 0.8F;
            float tailY = -dy * length * 0.8F;
            float tailZ = -dz * length * 0.8F;
            DawnBowMesh.arrow(vc, m, tailX, tailY, tailZ, dx, dy, dz, camX, camY, camZ, power, scale, 1.0F, pulse);

            // A thin trail behind the fletching.
            float headW = DawnBowMesh.headWidth(power, scale);
            float trail = Mth.lerp(power, 1.5F, 3.5F) * scale;
            float endX = tailX - dx * trail;
            float endY = tailY - dy * trail;
            float endZ = tailZ - dz * trail;
            DawnBowMesh.streak(vc, m, tailX, tailY, tailZ, endX, endY, endZ, camX, camY, camZ,
                    headW * 0.5F, 0.0F, 120, 190, 255, 0.25F, 0.0F);
            DawnBowMesh.streak(vc, m, tailX, tailY, tailZ, endX, endY, endZ, camX, camY, camZ,
                    headW * 0.08F, LAYER_LIFT, 255, 240, 190, 0.7F, 0.0F);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }
}