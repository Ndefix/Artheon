package com.ndefix.artheon.seal;

/** Every balance number of the Seal of a Hundred Blades in one place. */
public final class BladeSealStats {

    // Lifecycle (ticks). Blades are launched only during ACTIVE.
    public static final int APPEAR_TICKS = 20;
    public static final int ACTIVE_TICKS = 120;
    public static final int FADE_TICKS = 15;

    public static final int COOLDOWN_TICKS = 45 * 20;

    // Geometry (blocks)
    public static final double RADIUS = 7.0;
    /** Wanted height of the circle above the target point. */
    public static final int HEIGHT_ABOVE_GROUND = 8;
    /** Minimum free blocks above the target point, otherwise the seal cannot be opened. */
    public static final int MIN_CLEARANCE = 2;
    public static final int GROUND_SEARCH_DEPTH = 6;
    public static final double TARGET_RANGE = 16.0;

    // Blades
    public static final int MAX_BLADES = 100;
    /** Ticks between two launches. */
    public static final int LAUNCH_INTERVAL = 1;
    /** Vanilla damage immunity lasts 20 ticks and lets a new hit through after 10, so more blades per mob would be wasted. */
    public static final int MOB_HIT_INTERVAL = 10;
    public static final float BLADE_DAMAGE = 4.0F;
    /** How far below the circle center the blade tip starts. */
    public static final double BLADE_START_OFFSET = 0.5;
    public static final double FALL_SPEED = 1.6;
    public static final int MIN_FALL_TICKS = 3;
    /** A mob must be at least this far below the circle center to be targeted. */
    public static final double MIN_FALL_DISTANCE = 1.0;
    public static final double MAX_FALL_DISTANCE = 20.0;
    /** Maximum horizontal lead used to predict where a moving mob will be. */
    public static final double MAX_LEAD = 2.5;
    public static final double HIT_RADIUS = 1.1;
    public static final double HIT_HALF_HEIGHT = 1.5;

    // Performance
    public static final int SCAN_INTERVAL = 5;
    public static final int MAX_MOBS = 32;

    // Safety
    public static final int MAX_PER_WORLD = 16;
    public static final double MAX_OWNER_DISTANCE = 32.0;

    private BladeSealStats() {
    }
}