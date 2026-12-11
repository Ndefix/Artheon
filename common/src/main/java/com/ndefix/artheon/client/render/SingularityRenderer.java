package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.singularity.SingularityEntity;
import com.ndefix.artheon.singularity.SingularityPhase;
import com.ndefix.artheon.singularity.SingularityVisuals;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * Draws the singularity procedurally: an opaque black core (debugQuads, no lighting, depth-writing),
 * then additive glow, rings, flashes and the shock wave (lightning). No textures, models or custom shaders.
 */
public class SingularityRenderer extends EntityRenderer<SingularityEntity> {

    /** Never loaded: this renderer uses no texture. */
    private static final ResourceLocation UNUSED_TEXTURE = Constants.id("textures/entity/singularity.png");

    public SingularityRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(SingularityEntity entity) {
        return UNUSED_TEXTURE;
    }

    @Override
    public void render(SingularityEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        SingularityPhase phase = entity.getPhase();
        float progress = entity.getClientPhaseProgress(partialTick);
        float time = entity.tickCount + partialTick;
        float pulse = SingularityVisuals.pulseFlash(entity.tickCount, partialTick);
        float flash = SingularityVisuals.flash(phase, progress);

        poseStack.pushPose();
        // Entities are drawn relative to their feet; the visual center is half a block higher.
        poseStack.translate(0.0, entity.getBbHeight() * 0.5, 0.0);
        Matrix4f pose = poseStack.last().pose();

        if (phase == SingularityPhase.DONE) {
            renderWave(bufferSource, pose, progress, flash);
        } else {
            renderCore(bufferSource, pose, phase, progress, time, pulse, flash);
        }

        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void renderCore(MultiBufferSource bufferSource, Matrix4f pose, SingularityPhase phase,
                            float progress, float time, float pulse, float flash) {
        float core = SingularityVisuals.coreRadius(phase, progress, time);
        float energy = SingularityVisuals.ringEnergy(phase, progress);
        float brightness = energy * (1.0F + 0.6F * pulse);

        // 1. Opaque black sphere first, so it hides the parts of the rings behind it.
        if (core > 0.01F) {
            VertexConsumer solid = bufferSource.getBuffer(RenderType.debugQuads());
            SingularityMesh.sphere(solid, pose, core, 0, 0, 0, 255, false);
        }

        // 2. Additive layer.
        VertexConsumer glow = bufferSource.getBuffer(RenderType.lightning());
        if (core > 0.01F) {
            int haloAlpha = Math.min(255, (int) (70.0F * brightness));
            SingularityMesh.sphere(glow, pose, core * (1.18F + 0.1F * pulse), 150, 60, 255, haloAlpha, true);
        }
        if (energy > 0.01F) {
            // Rings breathe slightly while the singularity is stable.
            float breathe = phase == SingularityPhase.ACTIVE ? 1.0F + 0.03F * Mth.sin(time * 0.3F) : 1.0F;
            float size = (0.3F + 0.7F * energy) * breathe;
            float spin = time * 0.12F + SingularityVisuals.extraSpin(phase, progress);

            // Violet ring.
            SingularityMesh.ring(glow, pose, 0.9F * size, 1.7F * size, 0.45F, spin,
                    165, 60, 255, 0.9F * brightness, 0.0F, 0, 0.0F);
            // Blue ring, counter-rotating.
            SingularityMesh.ring(glow, pose, 1.1F * size, 2.2F * size, -0.7F, -spin * 1.4F,
                    60, 140, 255, 0.9F * brightness, 0.0F, 0, 0.0F);
            // Wide accretion disk with rotating spiral arms.
            SingularityMesh.ring(glow, pose, 0.7F * size, 2.8F * size, 0.12F, spin * 0.8F,
                    190, 110, 255, 0.8F * brightness, 0.0F, 3, -time * 0.35F);
        }

        renderFlash(glow, pose, flash);
    }

    private void renderWave(MultiBufferSource bufferSource, Matrix4f pose, float progress, float flash) {
        VertexConsumer glow = bufferSource.getBuffer(RenderType.lightning());

        float radius = SingularityVisuals.waveRadius(progress);
        float fade = SingularityVisuals.waveAlpha(progress);
        if (radius >= 0.05F && fade > 0.01F) {
            float thickness = 0.8F + 1.2F * progress;
            float inner = Math.max(0.0F, radius - thickness);

            // Horizontal and vertical rings plus a faint shell give the wave volume.
            SingularityMesh.ring(glow, pose, inner, radius, 0.0F, 0.0F, 190, 210, 255, 0.0F, 0.9F * fade, 0, 0.0F);
            SingularityMesh.ring(glow, pose, inner, radius, 1.5708F, 0.0F, 170, 120, 255, 0.0F, 0.7F * fade, 0, 0.0F);
            SingularityMesh.sphere(glow, pose, radius, 130, 90, 255, (int) (28.0F * fade), true);
        }

        renderFlash(glow, pose, flash);
    }

    /** White-blue burst at the moment the singularity collapses and releases the wave. */
    private void renderFlash(VertexConsumer glow, Matrix4f pose, float flash) {
        if (flash <= 0.01F) {
            return;
        }
        float radius = 0.5F + 1.5F * flash;
        SingularityMesh.sphere(glow, pose, radius, 200, 220, 255, Math.min(255, (int) (170.0F * flash)), true);
        SingularityMesh.sphere(glow, pose, radius * 1.6F, 150, 90, 255, Math.min(255, (int) (50.0F * flash)), true);
    }
}