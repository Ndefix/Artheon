package com.ndefix.artheon.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.ndefix.artheon.Constants;
import com.ndefix.artheon.eye.AbyssEyeEntity;
import com.ndefix.artheon.eye.AbyssEyeGeometry;
import com.ndefix.artheon.eye.AbyssEyePhase;
import com.ndefix.artheon.eye.AbyssEyeStats;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.UUID;

/**
 * Draws the Eye of the Abyss: voxel eyeball with lids and tentacles, a pixel-art halo behind it, a sigil under
 * the owner and additive cube effects. The order matters: opaque voxels, then textured glow, then lightning.
 * A VertexConsumer is never reused after another render type was requested.
 */
public class AbyssEyeRenderer extends EntityRenderer<AbyssEyeEntity> {

    private static final ResourceLocation VOXEL_TEXTURE = Constants.id("textures/entity/abyss_eye_voxel.png");
    private static final ResourceLocation HALO_TEXTURE = Constants.id("textures/entity/abyss_eye_halo.png");
    private static final ResourceLocation SIGIL_TEXTURE = Constants.id("textures/entity/abyss_eye_sigil.png");

    private static final int VIOLET = 0xA93CF0;
    private static final int PINK = 0xFF70E8;
    private static final int CRIMSON = 0xE0183C;
    private static final int ORANGE = 0xFF8A30;
    private static final int GOLD = 0xFFC640;

    public AbyssEyeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(AbyssEyeEntity entity) {
        return VOXEL_TEXTURE;
    }

    @Override
    public void render(AbyssEyeEntity entity, float entityYaw, float partialTick, PoseStack poseStack,
                       MultiBufferSource bufferSource, int packedLight) {
        UUID ownerId = entity.getOwnerId();
        Player owner = ownerId == null ? null : entity.level().getPlayerByUUID(ownerId);
        if (owner != null && entity.isPlaced()) {
            draw(entity, owner, partialTick, poseStack, bufferSource);
        }
        super.render(entity, entityYaw, partialTick, poseStack, bufferSource, packedLight);
    }

    private void draw(AbyssEyeEntity entity, Player owner, float partialTick, PoseStack poseStack,
                      MultiBufferSource bufferSource) {
        AbyssEyePhase phase = entity.getPhase();
        float phaseTime = entity.getPhaseTime(partialTick);
        float time = entity.tickCount + partialTick;
        // ACTIVE has a variable length and needs no progress.
        float progress = phase == AbyssEyePhase.ACTIVE ? 0.0F
                : Mth.clamp(phaseTime / phase.duration(0), 0.0F, 1.0F);

        float scale = 1.0F;
        float openness = 1.0F;
        float charge = 0.0F;
        int pupilHalf = 0;
        int iris = VIOLET;
        int core = entity.isAscended() ? GOLD : PINK;
        int glow = entity.isAscended() ? GOLD : PINK;

        switch (phase) {
            case SUMMON -> {
                scale = easeOut(progress);
                openness = 0.0F;
            }
            case OPENING -> openness = easeOutBack(progress);
            case ACTIVE -> {
                // A short blink from time to time, never while locking on.
                float blink = time % 70.0F;
                if (blink < 5.0F && entity.getTargetId() < 0) {
                    openness = Math.abs(blink - 2.5F) / 2.5F;
                }
                if (entity.getTargetId() >= 0) {
                    charge = entity.getLockProgress(partialTick);
                    pupilHalf = charge > 0.5F ? 2 : 1;
                }
            }
            case FINALE -> {
                charge = Mth.clamp(phaseTime / AbyssEyeStats.FINALE_FIRE_TICK, 0.0F, 1.0F);
                iris = CRIMSON;
                core = ORANGE;
                glow = CRIMSON;
                openness = 1.0F + 0.25F * charge;
                pupilHalf = charge >= 1.0F ? 0 : 2;
                scale = 1.0F + 0.25F * (charge < 1.0F ? charge : Math.max(0.0F, 1.0F - (progress - 0.66F) * 6.0F));
            }
            case CLOSING -> {
                openness = Math.max(0.0F, 1.0F - progress * 2.5F);
                float shrink = Mth.clamp((progress - 0.4F) / 0.45F, 0.0F, 1.0F);
                scale = 1.0F - shrink * shrink;
            }
        }

        Vec3 origin = entity.getPosition(partialTick);
        Vec3 center = entity.center(owner, partialTick).subtract(origin);
        if (phase == AbyssEyePhase.FINALE && charge < 1.0F) {
            // Trembles with rage before the volley.
            center = center.add(Mth.sin(time * 4.1F) * 0.05 * charge, Mth.sin(time * 5.3F) * 0.05 * charge, 0.0);
        }
        float yaw = entity.getGazeYaw(partialTick);
        float pitch = entity.getGazePitch(partialTick);
        float size = AbyssEyeGeometry.VOXEL * scale;

        // 1. Opaque voxels.
        VertexConsumer voxels = bufferSource.getBuffer(RenderType.entityCutoutNoCull(VOXEL_TEXTURE));
        if (scale > 0.02F) {
            poseStack.pushPose();
            poseStack.translate(center.x, center.y, center.z);
            AbyssEyeMesh.orient(poseStack, yaw, pitch);
            AbyssEyeMesh.eyeball(voxels, poseStack.last(), size, pupilHalf, iris, core);
            AbyssEyeMesh.lids(voxels, poseStack.last(), size, openness, glow, time);
            AbyssEyeMesh.tentacles(voxels, poseStack.last(), size, time, glow, scale);
            poseStack.popPose();
        }
        boolean satellites = entity.isAscended() && phase != AbyssEyePhase.SUMMON && scale > 0.02F;
        if (satellites) {
            for (int i = 1; i <= 2; i++) {
                Vec3 at = center.add(AbyssEyeGeometry.satelliteOffset(i, time));
                float small = size * 0.38F;
                poseStack.pushPose();
                poseStack.translate(at.x, at.y, at.z);
                AbyssEyeMesh.orient(poseStack, yaw, pitch);
                AbyssEyeMesh.eyeball(voxels, poseStack.last(), small, pupilHalf, iris, core);
                AbyssEyeMesh.lids(voxels, poseStack.last(), small, openness, glow, time + i * 20.0F);
                poseStack.popPose();
            }
        }

        // 2. Pixel-art halo behind the eye: two rings turning against each other.
        float haloFade = phase == AbyssEyePhase.SUMMON ? progress
                : phase == AbyssEyePhase.CLOSING ? 1.0F - progress : 1.0F;
        float spin = phase == AbyssEyePhase.FINALE ? time * 9.0F : time * 1.5F;
        VertexConsumer halo = bufferSource.getBuffer(RenderType.eyes(HALO_TEXTURE));
        poseStack.pushPose();
        poseStack.translate(center.x, center.y, center.z);
        AbyssEyeMesh.orient(poseStack, yaw, pitch);
        haloQuad(poseStack, halo, -1.15F, 2.1F * scale, spin, glow, haloFade);
        haloQuad(poseStack, halo, -1.6F, 2.8F * scale, -spin * 0.6F, iris, haloFade * 0.6F);
        poseStack.popPose();

        // 3. Sigil under the owner.
        VertexConsumer sigil = bufferSource.getBuffer(RenderType.eyes(SIGIL_TEXTURE));
        Vec3 feet = owner.getPosition(partialTick).subtract(origin);
        poseStack.pushPose();
        poseStack.translate(feet.x, feet.y + 0.04, feet.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(time * 1.2F));
        flatQuad(sigil, poseStack.last().pose(), 2.4F * (phase == AbyssEyePhase.SUMMON ? easeOut(progress) : 1.0F),
                iris, haloFade * 0.8F);
        poseStack.popPose();

        // 4. Additive cubes and rings.
        VertexConsumer light = bufferSource.getBuffer(RenderType.lightning());
        poseStack.pushPose();
        poseStack.translate(center.x, center.y, center.z);
        effects(entity, light, poseStack, phase, progress, time, charge, scale, openness, yaw, pitch, iris, glow);
        poseStack.popPose();

        if (phase == AbyssEyePhase.ACTIVE && entity.getTargetId() >= 0) {
            telegraph(entity, light, poseStack, owner, partialTick, center, origin, charge, glow);
        }
    }

    private static void effects(AbyssEyeEntity entity, VertexConsumer vc, PoseStack pose, AbyssEyePhase phase,
                                float progress, float time, float charge, float scale, float openness,
                                float yaw, float pitch, int iris, int glow) {
        // Orbiting rune cubes.
        for (int i = 0; i < 10; i++) {
            float angle = time * 0.09F + i * Mth.TWO_PI / 10.0F;
            float radius = 1.75F * scale;
            spark(vc, pose, Mth.cos(angle) * radius, Mth.sin(angle * 2.0F + time * 0.05F) * 0.35F,
                    Mth.sin(angle) * radius, 0.06F * scale, time + i, (i & 1) == 0 ? glow : iris, 0.85F);
        }

        // Glow in front of the iris.
        if (openness > 0.4F && scale > 0.2F) {
            pose.pushPose();
            AbyssEyeMesh.orient(pose, yaw, pitch);
            float half = (0.2F + 0.25F * charge) * scale;
            BoxMesh.box(vc, pose.last().pose(), -half, -half, 0.95F * scale, half, half, 1.0F * scale,
                    (iris >> 16) & 0xFF, (iris >> 8) & 0xFF, iris & 0xFF, alpha(0.18F + 0.35F * charge));
            if (charge > 0.0F && charge < 1.0F) {
                // Energy gathering into the pupil.
                for (int i = 0; i < 8; i++) {
                    float angle = i * Mth.TWO_PI / 8.0F + time * 0.3F;
                    float out = 1.4F * (1.0F - charge);
                    spark(vc, pose, Mth.cos(angle) * out, Mth.sin(angle) * out,
                            (float) AbyssEyeGeometry.PUPIL_DISTANCE + 0.25F + out * 0.5F, 0.07F, time, glow, charge);
                }
            }
            pose.popPose();
        }

        switch (phase) {
            case SUMMON -> {
                // A spiral of void cubes collapsing into the closed eye.
                for (int i = 0; i < 28; i++) {
                    float angle = i * 0.7F + time * 0.35F;
                    float radius = (1.0F - progress) * 3.2F + 1.1F;
                    float height = ((i % 7) - 3) * 0.35F * (1.0F - progress);
                    spark(vc, pose, Mth.cos(angle) * radius, height, Mth.sin(angle) * radius,
                            0.11F * (0.4F + progress), time + i, (i & 1) == 0 ? iris : glow, 0.9F);
                }
            }
            case OPENING -> {
                float inverse = 1.0F - progress;
                spark(vc, pose, 0.0F, 0.0F, 0.0F, 0.5F + 2.0F * progress, time, glow, 0.35F * inverse);
                ring(vc, pose, progress * 4.5F, 0.0F, glow, inverse);
                ring(vc, pose, progress * 3.0F, Mth.HALF_PI, iris, inverse);
            }
            case FINALE -> {
                if (charge < 1.0F) {
                    for (int i = 0; i < 36; i++) {
                        float angle = i * 2.4F + time * 0.2F;
                        float height = ((i % 9) - 4) / 4.0F;
                        float radius = 4.5F * (1.0F - (charge + i * 0.031F) % 1.0F) + 0.8F;
                        float flat = Mth.sqrt(1.0F - height * height * 0.8F);
                        spark(vc, pose, Mth.cos(angle) * radius * flat, height * radius,
                                Mth.sin(angle) * radius * flat, 0.09F, time, (i & 1) == 0 ? glow : ORANGE, 0.9F);
                    }
                } else {
                    float k = Mth.clamp((progress - 0.66F) / 0.34F, 0.0F, 1.0F);
                    ring(vc, pose, 1.0F + 7.0F * k, 0.0F, ORANGE, 1.0F - k);
                    ring(vc, pose, 1.0F + 5.0F * k, Mth.HALF_PI, CRIMSON, 1.0F - k);
                    spark(vc, pose, 0.0F, 0.0F, 0.0F, 1.0F + 1.5F * k, time * 3.0F, ORANGE, 0.5F * (1.0F - k));
                }
            }
            case CLOSING -> {
                float k = Mth.clamp((progress - 0.75F) / 0.25F, 0.0F, 1.0F);
                if (k > 0.0F) {
                    ring(vc, pose, 0.3F + 4.0F * k, 0.0F, glow, 1.0F - k);
                    spark(vc, pose, 0.0F, 0.0F, 0.0F, 0.6F * (1.0F - k), time * 4.0F, 0xFFFFFF, 1.0F - k);
                    for (int i = 0; i < 14; i++) {
                        float angle = i * Mth.TWO_PI / 14.0F;
                        spark(vc, pose, Mth.cos(angle) * 3.0F * k, ((i % 3) - 1) * k, Mth.sin(angle) * 3.0F * k,
                                0.12F * (1.0F - k), time, iris, 1.0F - k);
                    }
                }
            }
            default -> {
            }
        }
    }

    /** A thin line from the pupil to the locked mob that thickens until the shot. */
    private static void telegraph(AbyssEyeEntity entity, VertexConsumer vc, PoseStack poseStack, Player owner,
                                  float partialTick, Vec3 center, Vec3 origin, float charge, int glow) {
        Entity target = entity.level().getEntity(entity.getTargetId());
        if (target == null) {
            return;
        }
        Vec3 end = target.getPosition(partialTick).add(0.0, target.getBbHeight() * 0.5, 0.0).subtract(origin);
        Vec3 delta = end.subtract(center);
        float length = (float) delta.length();
        if (length < 1.5F) {
            return;
        }
        poseStack.pushPose();
        poseStack.translate(center.x, center.y, center.z);
        AbyssEyeMesh.orient(poseStack, (float) Math.atan2(delta.x, delta.z),
                (float) Math.atan2(-delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z)));
        float width = 0.008F + 0.02F * charge;
        BoxMesh.box(vc, poseStack.last().pose(), -width, -width, (float) AbyssEyeGeometry.PUPIL_DISTANCE,
                width, width, length, (glow >> 16) & 0xFF, (glow >> 8) & 0xFF, glow & 0xFF,
                alpha(0.25F + 0.5F * charge));
        poseStack.popPose();
    }

    static void spark(VertexConsumer vc, PoseStack pose, float x, float y, float z, float half, float time,
                      int rgb, float opacity) {
        if (half <= 0.005F || opacity <= 0.01F) {
            return;
        }
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.YP.rotation(time * 0.15F));
        pose.mulPose(Axis.XP.rotationDegrees(45.0F));
        CubeMesh.colored(vc, pose.last().pose(), half, (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF,
                alpha(opacity));
        pose.popPose();
    }

    private static void ring(VertexConsumer vc, PoseStack pose, float radius, float tilt, int rgb, float opacity) {
        SingularityMesh.ring(vc, pose.last().pose(), radius * 0.8F, radius, tilt, 0.0F,
                (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 0.0F, Mth.clamp(opacity, 0.0F, 1.0F), 0, 0.0F);
    }

    /** Vertical quad in the local XY plane, both windings. Additive blending: fading darkens the colour. */
    private static void haloQuad(PoseStack pose, VertexConsumer vc, float z, float half, float degrees, int rgb,
                                 float fade) {
        if (half <= 0.05F || fade <= 0.01F) {
            return;
        }
        pose.pushPose();
        pose.translate(0.0F, 0.0F, z);
        pose.mulPose(Axis.ZP.rotationDegrees(degrees));
        Matrix4f m = pose.last().pose();
        vertex(vc, m, -half, -half, 0.0F, 0.0F, 0.0F, rgb, fade);
        vertex(vc, m, -half, half, 0.0F, 0.0F, 1.0F, rgb, fade);
        vertex(vc, m, half, half, 0.0F, 1.0F, 1.0F, rgb, fade);
        vertex(vc, m, half, -half, 0.0F, 1.0F, 0.0F, rgb, fade);

        vertex(vc, m, half, -half, 0.0F, 1.0F, 0.0F, rgb, fade);
        vertex(vc, m, half, half, 0.0F, 1.0F, 1.0F, rgb, fade);
        vertex(vc, m, -half, half, 0.0F, 0.0F, 1.0F, rgb, fade);
        vertex(vc, m, -half, -half, 0.0F, 0.0F, 0.0F, rgb, fade);
        pose.popPose();
    }

    /** Horizontal quad, both windings. */
    private static void flatQuad(VertexConsumer vc, Matrix4f m, float half, int rgb, float fade) {
        if (half <= 0.05F || fade <= 0.01F) {
            return;
        }
        vertex(vc, m, -half, 0.0F, -half, 0.0F, 0.0F, rgb, fade);
        vertex(vc, m, -half, 0.0F, half, 0.0F, 1.0F, rgb, fade);
        vertex(vc, m, half, 0.0F, half, 1.0F, 1.0F, rgb, fade);
        vertex(vc, m, half, 0.0F, -half, 1.0F, 0.0F, rgb, fade);

        vertex(vc, m, half, 0.0F, -half, 1.0F, 0.0F, rgb, fade);
        vertex(vc, m, half, 0.0F, half, 1.0F, 1.0F, rgb, fade);
        vertex(vc, m, -half, 0.0F, half, 0.0F, 1.0F, rgb, fade);
        vertex(vc, m, -half, 0.0F, -half, 0.0F, 0.0F, rgb, fade);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, float u, float v,
                               int rgb, float fade) {
        vc.addVertex(m, x, y, z)
                .setColor((int) (((rgb >> 16) & 0xFF) * fade), (int) (((rgb >> 8) & 0xFF) * fade),
                        (int) ((rgb & 0xFF) * fade), alpha(fade))
                .setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT)
                .setNormal(0.0F, 1.0F, 0.0F);
    }

    private static float easeOut(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv;
    }

    private static float easeOutBack(float t) {
        float s = t - 1.0F;
        return 1.0F + 2.7F * s * s * s + 1.7F * s * s;
    }

    private static int alpha(float value) {
        return Mth.clamp((int) (value * 255.0F), 0, 255);
    }
}
