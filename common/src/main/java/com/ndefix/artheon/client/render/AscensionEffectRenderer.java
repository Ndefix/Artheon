package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws every ascended effect with the additive "lightning" render type: glowing, untextured, no custom shader.
 * All geometry helpers used here write both windings.
 */
public class AscensionEffectRenderer extends EntityRenderer<AscensionEffectEntity> {

    /** Required by EntityRenderer, never sampled. */
    private static final ResourceLocation UNUSED = ResourceLocation.withDefaultNamespace("textures/misc/white.png");

    private static final int GOLD = 0xFFC640;
    private static final int PALE_GOLD = 0xFFF0B0;
    private static final int CYAN = 0x40E0FF;
    private static final int VIOLET = 0xA050FF;
    private static final int ORANGE = 0xFF7820;

    public AscensionEffectRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(AscensionEffectEntity entity) {
        return UNUSED;
    }

    @Override
    public void render(AscensionEffectEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        float time = entity.tickCount + partialTick;
        float life = entity.getLifetime();
        float progress = Mth.clamp(time / life, 0.0F, 1.0F);
        // Fades in during 4 ticks and out during the last 10.
        float fade = Mth.clamp(Math.min(time / 4.0F, (life - time) / 10.0F), 0.0F, 1.0F);
        float radius = entity.getRadius();
        VertexConsumer vc = bufferSource.getBuffer(RenderType.lightning());

        poseStack.pushPose();
        switch (entity.getEffectType()) {
            case ASCEND -> ascend(vc, poseStack, time, progress, fade);
            case RIFT_ECHO -> riftEcho(vc, poseStack, time, fade);
            case RIFT_BURST -> burst(vc, poseStack, time, progress, radius, CYAN, VIOLET);
            case SUPERNOVA -> supernova(vc, poseStack, time, radius, fade);
            case JUDGEMENT -> judgement(vc, poseStack, entity, time, radius, fade);
            case AEGIS_CROWN -> crown(vc, poseStack, time, radius, fade);
            case SOLAR_BEAM -> solarBeam(vc, poseStack, entity, partialTick, time, fade);
            case TEMPEST -> PixelStormMesh.cloud(poseStack, bufferSource, entity, time, radius, fade);
            case SUNBURST -> burst(vc, poseStack, time, progress, radius, PALE_GOLD, ORANGE);
            case ALL_SEEING -> allSeeing(vc, poseStack, entity, partialTick, time, fade);
        }
        poseStack.popPose();
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private static void ascend(VertexConsumer vc, PoseStack pose, float time, float progress, float fade) {
        ring(vc, pose, 0.1F, 0.4F + 2.6F * progress, 0.0F, 0.0F, GOLD, 0.9F * fade, 0);
        ring(vc, pose, 0.7F, 1.0F, 0.0F, time * 0.25F, PALE_GOLD, 0.8F * fade, 4);
        BoxMesh.box(vc, pose.last().pose(), -0.12F, 0.0F, -0.12F, 0.12F, 5.0F, 0.12F, 255, 220, 120, a(0.35F * fade));
        for (int i = 0; i < 16; i++) {
            float angle = time * 0.3F + i * 0.8F;
            float height = (i * 0.19F + time * 0.07F) % 3.0F;
            cube(vc, pose, Mth.cos(angle) * 0.9F, height, Mth.sin(angle) * 0.9F, 0.06F, time, PALE_GOLD, fade);
        }
    }

    private static void riftEcho(VertexConsumer vc, PoseStack pose, float time, float fade) {
        pose.translate(0.0F, 1.0F, 0.0F);
        ring(vc, pose, 0.6F, 0.85F, Mth.HALF_PI, time * 0.08F, CYAN, 0.9F * fade, 5);
        ring(vc, pose, 0.35F, 0.55F, Mth.HALF_PI, -time * 0.13F, VIOLET, 0.8F * fade, 3);
        ring(vc, pose, 0.9F, 1.0F, 0.3F, time * 0.05F, GOLD, 0.6F * fade, 0);
        cube(vc, pose, 0.0F, 0.0F, 0.0F, 0.16F + 0.03F * Mth.sin(time * 0.3F), time, 0xE0FFFF, fade);
        for (int i = 0; i < 8; i++) {
            float angle = time * 0.1F + i * Mth.TWO_PI / 8.0F;
            cube(vc, pose, Mth.cos(angle) * 1.1F, Mth.sin(angle * 2.0F) * 0.5F, Mth.sin(angle) * 1.1F,
                    0.05F, time, CYAN, fade);
        }
    }

    /** Expanding rings in three planes, a shrinking core and rays. */
    private static void burst(VertexConsumer vc, PoseStack pose, float time, float progress, float radius,
                              int inner, int outer) {
        float inv = 1.0F - progress;
        float size = radius * (1.0F - inv * inv * inv);
        ring(vc, pose, size * 0.6F, size, 0.0F, 0.0F, inner, inv, 0);
        ring(vc, pose, size * 0.7F, size, Mth.HALF_PI, 0.0F, outer, 0.8F * inv, 0);
        ring(vc, pose, size * 0.7F, size, Mth.HALF_PI, Mth.HALF_PI, outer, 0.8F * inv, 0);
        cube(vc, pose, 0.0F, 0.0F, 0.0F, radius * 0.22F * inv, time, inner, inv);
        cube(vc, pose, 0.0F, 0.0F, 0.0F, radius * 0.4F * inv, -time, outer, 0.35F * inv);
        rays(vc, pose.last().pose(), size * 1.15F, 12, time * 0.04F, inner, inv);
    }

    private static void supernova(VertexConsumer vc, PoseStack pose, float time, float radius, float fade) {
        float detonation = AscensionEffectEntity.SUPERNOVA_DETONATION;
        if (time < detonation) {
            float k = time / detonation;
            float size = 1.6F * (1.0F - k) + 0.2F;
            cube(vc, pose, 0.0F, 0.0F, 0.0F, size * 0.5F, time * 3.0F, 0xFFFFFF, 0.9F);
            cube(vc, pose, 0.0F, 0.0F, 0.0F, size, -time * 2.0F, VIOLET, 0.4F);
            rays(vc, pose.last().pose(), 5.0F * (1.0F - k), 16, time * 0.2F, GOLD, k);
            return;
        }
        float k = Mth.clamp((time - detonation) / 20.0F, 0.0F, 1.0F);
        burst(vc, pose, time, k, radius, PALE_GOLD, VIOLET);
        float glow = (1.0F - k) * fade;
        BoxMesh.box(vc, pose.last().pose(), -0.3F * glow, -1.0F, -0.3F * glow, 0.3F * glow, 14.0F, 0.3F * glow,
                255, 220, 150, a(0.6F * glow));
        ring(vc, pose, radius * 0.3F, radius * k, 0.35F, time * 0.1F, ORANGE, glow, 6);
    }

    /** A giant sword of light falls point first, then shock rings spread from it. */
    private static void judgement(VertexConsumer vc, PoseStack pose, AscensionEffectEntity entity, float time,
                                  float radius, float fade) {
        float impact = AscensionEffectEntity.JUDGEMENT_IMPACT;
        float fall = Mth.clamp(time / impact, 0.0F, 1.0F);
        float height = (float) (entity.getOffset().y + 2.0) * (1.0F - fall * fall * fall);

        pose.pushPose();
        pose.translate(0.0F, height - 0.4F, 0.0F);
        pose.mulPose(Axis.YP.rotationDegrees((entity.getId() * 47) % 360));
        Matrix4f m = pose.last().pose();
        // Tip, blade, fuller, crossguard, grip, pommel.
        BoxMesh.box(vc, m, -0.18F, 0.0F, -0.06F, 0.18F, 0.5F, 0.06F, 255, 235, 170, a(0.9F * fade));
        BoxMesh.box(vc, m, -0.42F, 0.5F, -0.08F, 0.42F, 4.6F, 0.08F, 255, 205, 90, a(0.75F * fade));
        BoxMesh.box(vc, m, -0.09F, 0.6F, -0.1F, 0.09F, 4.5F, 0.1F, 255, 255, 235, a(0.9F * fade));
        BoxMesh.box(vc, m, -0.65F, 0.5F, -0.14F, 0.65F, 4.5F, 0.14F, 255, 160, 40, a(0.2F * fade));
        BoxMesh.box(vc, m, -1.25F, 4.6F, -0.2F, 1.25F, 5.0F, 0.2F, 255, 180, 50, a(0.9F * fade));
        BoxMesh.box(vc, m, -0.16F, 5.0F, -0.16F, 0.16F, 6.2F, 0.16F, 200, 110, 40, a(0.9F * fade));
        BoxMesh.box(vc, m, -0.3F, 6.2F, -0.3F, 0.3F, 6.7F, 0.3F, 255, 230, 140, a(fade));
        pose.popPose();

        if (time >= impact) {
            float k = Mth.clamp((time - impact) / 14.0F, 0.0F, 1.0F);
            float size = radius * (1.0F - (1.0F - k) * (1.0F - k));
            pose.translate(0.0F, 0.05F, 0.0F);
            ring(vc, pose, size * 0.5F, size, 0.0F, 0.0F, PALE_GOLD, 1.0F - k, 0);
            ring(vc, pose, size * 0.9F, size * 1.4F, 0.0F, 0.0F, ORANGE, 0.7F * (1.0F - k), 0);
            ring(vc, pose, 1.2F, 2.4F, 0.0F, time * 0.15F, GOLD, 0.8F * fade, 8);
            rays(vc, pose.last().pose(), size, 8, 0.4F, GOLD, 1.0F - k);
        }
    }

    /** Golden halos around an ascended dome. The entity sits at the center of the dome's base. */
    private static void crown(VertexConsumer vc, PoseStack pose, float time, float radius, float fade) {
        ring(vc, pose, radius * 1.02F, radius * 1.1F, 0.0F, time * 0.04F, GOLD, 0.8F * fade, 12);
        pose.pushPose();
        pose.translate(0.0F, radius + 0.6F, 0.0F);
        ring(vc, pose, 1.0F, 1.35F, 0.0F, -time * 0.1F, PALE_GOLD, 0.9F * fade, 6);
        cube(vc, pose, 0.0F, 0.0F, 0.0F, 0.3F, time, GOLD, fade);
        rays(vc, pose.last().pose(), 2.2F, 8, time * 0.05F, GOLD, 0.6F * fade);
        pose.popPose();
        for (int i = 0; i < 6; i++) {
            float angle = time * 0.06F + i * Mth.TWO_PI / 6.0F;
            float y = 2.0F + 1.2F * Mth.sin(time * 0.08F + i);
            cube(vc, pose, Mth.cos(angle) * (radius + 0.3F), y, Mth.sin(angle) * (radius + 0.3F),
                    0.18F, time, PALE_GOLD, fade);
        }
    }

    private void solarBeam(VertexConsumer vc, PoseStack pose, AscensionEffectEntity entity, float partialTick,
                           float time, float fade) {
        Vec3 end = entity.getOffset();
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(entity.getPosition(partialTick));
        Matrix4f m = pose.last().pose();
        ribbon(vc, m, Vec3.ZERO, end, camera, 0.28F, ORANGE, 0.45F * fade);
        ribbon(vc, m, Vec3.ZERO, end, camera, 0.1F, 0xFFFFE0, fade);
        pose.translate(end.x, end.y, end.z);
        cube(vc, pose, 0.0F, 0.0F, 0.0F, 0.3F * fade, time * 4.0F, PALE_GOLD, fade);
        ring(vc, pose, 0.2F, 0.3F + time * 0.12F, 0.0F, 0.0F, GOLD, fade, 0);
    }

    private void tempest(VertexConsumer vc, PoseStack pose, AscensionEffectEntity entity, float partialTick,
                         float time, float radius, float fade) {
        ring(vc, pose, 0.3F, radius * 0.45F, 0.0F, time * 0.2F, VIOLET, 0.75F * fade, 3);
        ring(vc, pose, radius * 0.25F, radius * 0.7F, 0.08F, time * 0.11F, 0x6090FF, 0.55F * fade, 5);
        ring(vc, pose, radius * 0.6F, radius, -0.06F, time * 0.06F, 0x5040C0, 0.45F * fade, 7);
        // Small crackling bolts inside the cloud.
        Vec3 camera = this.entityRenderDispatcher.camera.getPosition().subtract(entity.getPosition(partialTick));
        for (int i = 0; i < 3; i++) {
            long seed = entity.getId() * 31L + (entity.tickCount / 3) * 977L + i;
            float angle = (seed % 628) / 100.0F;
            LightningBoltMesh.draw(vc, pose.last().pose(),
                    Mth.cos(angle) * radius * 0.7F, 0.2F, Mth.sin(angle) * radius * 0.7F,
                    (float) camera.x, (float) camera.y, (float) camera.z, seed, 0.5F, 1.0F, 0.8F * fade);
        }
        // Marks the storm's area on the ground.
        pose.translate(0.0F, (float) entity.getOffset().y + 0.05F, 0.0F);
        ring(vc, pose, radius * 0.93F, radius, 0.0F, -time * 0.08F, VIOLET, 0.6F * fade, 6);
    }

    private static void allSeeing(VertexConsumer vc, PoseStack pose, AscensionEffectEntity entity, float partialTick,
                                  float time, float fade) {
        Player owner = entity.getOwnerId() == null ? null : entity.level().getPlayerByUUID(entity.getOwnerId());
        if (owner == null) {
            return;
        }
        // The entity only follows every other tick, so the halo is placed from the owner's smooth position.
        Vec3 offset = owner.getPosition(partialTick).subtract(entity.getPosition(partialTick));
        pose.translate(offset.x, offset.y + owner.getBbHeight() + 0.45, offset.z);
        ring(vc, pose, 0.34F, 0.44F, 0.0F, time * 0.05F, GOLD, 0.85F * fade, 0);
        ring(vc, pose, 0.5F, 0.58F, 0.25F, -time * 0.09F, 0x50FF90, 0.7F * fade, 3);
        for (int i = 0; i < 3; i++) {
            float angle = time * 0.12F + i * Mth.TWO_PI / 3.0F;
            cube(vc, pose, Mth.cos(angle) * 0.62F, 0.08F * Mth.sin(time * 0.2F + i), Mth.sin(angle) * 0.62F,
                    0.045F, time, PALE_GOLD, fade);
        }
    }

    private static void ring(VertexConsumer vc, PoseStack pose, float inner, float outer, float tilt, float spin,
                             int rgb, float alpha, int arms) {
        SingularityMesh.ring(vc, pose.last().pose(), inner, outer, tilt, spin,
                (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 0.0F, Mth.clamp(alpha, 0.0F, 1.0F), arms, spin * 3.0F);
    }

    private static void cube(VertexConsumer vc, PoseStack pose, float x, float y, float z, float half, float time,
                             int rgb, float alpha) {
        if (half <= 0.005F) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(time * 0.15F));
        pose.mulPose(Axis.XP.rotationDegrees(45.0F));
        CubeMesh.colored(vc, pose.last().pose(), half, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, a(alpha));
        pose.popPose();
    }

    /** Thin spikes from the center, alternating slightly up and down. */
    private static void rays(VertexConsumer vc, Matrix4f m, float length, int count, float spin, int rgb, float alpha) {
        if (length <= 0.05F) {
            return;
        }
        for (int i = 0; i < count; i++) {
            float angle = spin + i * Mth.TWO_PI / count;
            Vec3 end = new Vec3(Mth.cos(angle) * length, (i % 3 - 1) * length * 0.35F, Mth.sin(angle) * length);
            Vec3 side = end.cross(new Vec3(0.0, 1.0, 0.0)).normalize().scale(0.08);
            quad(vc, m, side, side.scale(-1.0), end, end, rgb, a(alpha), 0);
        }
    }

    /** A straight beam turned towards the camera. */
    private static void ribbon(VertexConsumer vc, Matrix4f m, Vec3 from, Vec3 to, Vec3 camera, float halfWidth,
                               int rgb, float alpha) {
        Vec3 side = to.subtract(from).cross(camera.subtract(from)).normalize().scale(halfWidth);
        quad(vc, m, from.add(side), from.subtract(side), to.subtract(side), to.add(side), rgb, a(alpha), a(alpha));
    }

    /** a-b is the start edge, c-d the end edge. Written with both windings. */
    private static void quad(VertexConsumer vc, Matrix4f m, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int rgb,
                             int startAlpha, int endAlpha) {
        vertex(vc, m, p0, rgb, startAlpha);
        vertex(vc, m, p1, rgb, startAlpha);
        vertex(vc, m, p2, rgb, endAlpha);
        vertex(vc, m, p3, rgb, endAlpha);

        vertex(vc, m, p3, rgb, endAlpha);
        vertex(vc, m, p2, rgb, endAlpha);
        vertex(vc, m, p1, rgb, startAlpha);
        vertex(vc, m, p0, rgb, startAlpha);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, Vec3 p, int rgb, int alpha) {
        vc.addVertex(m, (float) p.x, (float) p.y, (float) p.z)
                .setColor((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha);
    }

    private static int a(float alpha) {
        return Mth.clamp((int) (alpha * 255.0F), 0, 255);
    }
}
