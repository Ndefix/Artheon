package com.ndefix.artheon.eye;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** Sizes and positions shared by the server and the renderers. */
public final class AbyssEyeGeometry {

    /** Edge of one voxel of the big eye (blocks). */
    public static final float VOXEL = 0.14F;
    /** Distance from the eye center to the pupil surface. */
    public static final double PUPIL_DISTANCE = 0.93;
    public static final double SATELLITE_ORBIT = 2.1;

    private static final double HOVER_ABOVE_HEAD = 1.8;
    private static final double CLEARANCE = 1.1;

    private AbyssEyeGeometry() {
    }

    /** Height of the eye center above the owner's feet; lowered under a ceiling. */
    public static double hoverHeight(Level level, Player owner) {
        double desired = owner.getBbHeight() + HOVER_ABOVE_HEAD;
        Vec3 top = owner.position().add(0.0, desired + CLEARANCE, 0.0);
        BlockHitResult hit = level.clip(new ClipContext(owner.getEyePosition(), top,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, owner));
        if (hit.getType() == HitResult.Type.MISS) {
            return desired;
        }
        return Math.max(owner.getBbHeight() + 0.5, hit.getLocation().y - owner.getY() - CLEARANCE);
    }

    /** Offset of a lesser eye (index 1 or 2) from the center of the big one. */
    public static Vec3 satelliteOffset(int index, float time) {
        double angle = time * 0.07 + (index - 1) * Math.PI;
        return new Vec3(Math.cos(angle) * SATELLITE_ORBIT,
                -0.1 + 0.25 * Math.sin(time * 0.11 + index),
                Math.sin(angle) * SATELLITE_ORBIT);
    }
}
