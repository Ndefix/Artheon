package com.ndefix.artheon.storm;

/** Every balance number of the Stormcaller's Sigil in one place. */
public final class StormcallerStats {

    public static final int COOLDOWN_TICKS = 20 * 20;

    // Targeting (blocks)
    public static final double TARGET_RANGE = 24.0;
    /** Hit boxes are inflated by this much when aiming, so a fast fight does not need pixel-perfect aim. */
    public static final double AIM_ASSIST = 0.5;
    /** Maximum distance of one jump. */
    public static final double CHAIN_RADIUS = 6.0;
    /** Total number of mobs hit, the aimed one included. */
    public static final int MAX_TARGETS = 8;
    /** Line-of-sight ray casts per jump; candidates are tried from the nearest one. */
    public static final int MAX_LOS_TESTS = 6;

    // Damage
    public static final float BASE_DAMAGE = 13.0F;
    /** Every jump deals this share of the previous hit. */
    public static final float DAMAGE_FALLOFF = 0.9F;

    // Timing (ticks)
    /** Delay between a hit and the next arc. */
    public static final int HOP_DELAY_TICKS = 3;
    /** Lifetime of one arc entity (it only has to outlive HOP_DELAY_TICKS so that the visual can fade out). */
    public static final int ARC_LIFETIME_TICKS = 10;

    // Visuals (blocks): the first bolt starts this high above the target, or right under a ceiling.
    public static final double SKY_HEIGHT = 8.0;
    public static final double MIN_SKY_HEIGHT = 1.5;

    private StormcallerStats() {
    }
}
