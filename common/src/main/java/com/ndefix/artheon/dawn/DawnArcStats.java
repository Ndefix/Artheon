package com.ndefix.artheon.dawn;

import net.minecraft.util.Mth;

/** Every balance number of the Arc of the Dawn in one place. */
public final class DawnArcStats {

    // Charge (ticks). MAX_CHARGE_TICKS of holding the key = full power.
    /** Releasing earlier than this fizzles: nothing is shot and no cooldown starts. */
    public static final int MIN_CHARGE_TICKS = 8;
    public static final int MAX_CHARGE_TICKS = 60;
    /** Safety net: a bow whose key release never arrived closes by itself. */
    public static final int MAX_HOLD_TICKS = 20 * 20;
    public static final int CHARGE_SOUND_INTERVAL = 4;

    // Animation (ticks)
    public static final int APPEAR_TICKS = 6;
    public static final int FADE_TICKS = 10;

    /** Starts when the arrow is loosed. */
    public static final int COOLDOWN_TICKS = 25 * 20;

    // Arrow. Every pair goes from MIN (power 0) to MAX (power 1 = full charge).
    public static final float MIN_DAMAGE = 4.0F;
    public static final float MAX_DAMAGE = 36.0F;
    /** Hit radius around the flight line (blocks); also the size of the glowing bolt. */
    public static final double MIN_RADIUS = 0.35;
    public static final double MAX_RADIUS = 1.1;
    /** Blocks per tick. Must stay below 3.9, the limit of the entity velocity packet. */
    public static final double MIN_SPEED = 2.0;
    public static final double MAX_SPEED = 3.0;
    public static final double MIN_RANGE = 32.0;
    public static final double MAX_RANGE = 64.0;
    /** How many hostile mobs one arrow can pass through. */
    public static final int MIN_PIERCE = 1;
    public static final int MAX_PIERCE = 5;

    // Aiming: the arrow starts at the bow (right and below the crosshair) and converges on the crosshair.
    public static final double CONVERGE_DISTANCE = 20.0;
    /** A target closer than this is not worth converging on; the plain look direction is used. */
    public static final double MIN_AIM_DISTANCE = 3.0;

    // Safety
    public static final int MAX_PER_WORLD = 16;

    private DawnArcStats() {
    }

    /** 0..1 power of a shot charged for the given number of ticks. */
    public static float power(int chargeTicks) {
        return Mth.clamp(chargeTicks / (float) MAX_CHARGE_TICKS, 0.0F, 1.0F);
    }

    public static float damage(float power) {
        return Mth.lerp(power, MIN_DAMAGE, MAX_DAMAGE);
    }

    public static double radius(float power) {
        return Mth.lerp((double) power, MIN_RADIUS, MAX_RADIUS);
    }

    public static double speed(float power) {
        return Mth.lerp((double) power, MIN_SPEED, MAX_SPEED);
    }

    public static int pierce(float power) {
        return MIN_PIERCE + Math.round(power * (MAX_PIERCE - MIN_PIERCE));
    }

    public static int lifetimeTicks(float power) {
        double range = Mth.lerp((double) power, MIN_RANGE, MAX_RANGE);
        return (int) Math.ceil(range / speed(power));
    }
}