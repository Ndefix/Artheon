package com.ndefix.artheon.aegis;

/** Every balance number of the Aegis of the Unbroken in one place. */
public final class AegisStats {

    // Lifecycle (ticks). The burst happens on the first tick; barrier and buffs last until the end of ACTIVE.
    public static final int APPEAR_TICKS = 12;
    public static final int ACTIVE_TICKS = 160;
    public static final int FADE_TICKS = 30;

    public static final int COOLDOWN_TICKS = 60 * 20;

    // Geometry (blocks)
    public static final double RADIUS = 6.0;
    /** Entities this far below the dome's base (its center) are not inside it, so caves under the dome are ignored. */
    public static final double BELOW_BASE_TOLERANCE = 3.0;
    /** The scan also tracks mobs this far outside the dome, so incoming ones are caught in time. */
    public static final double SCAN_MARGIN = 3.0;
    /** How far below the player the spawner looks for the ground when the player is in the air. */
    public static final int GROUND_SEARCH_DEPTH = 4;

    // Opening burst: hostile mobs inside are thrown out. Strength depends on the distance they still have to travel.
    public static final double BURST_MARGIN = 2.0;
    /** Roughly the horizontal distance (in blocks) a mob travels per 1.0 of knockback strength. */
    public static final double BURST_TRAVEL = 8.0;
    public static final double BURST_KNOCKBACK_MIN = 0.35;
    public static final double BURST_KNOCKBACK_MAX = 1.3;

    // Barrier: velocity added every tick to every hostile mob inside the dome.
    public static final double BARRIER_PUSH = 0.2;

    // Buffs
    public static final int BUFF_INTERVAL = 10;
    public static final int RESISTANCE_DURATION = 30;
    public static final int RESISTANCE_AMPLIFIER = 1;
    public static final int ABSORPTION_AMPLIFIER = 1;

    // Performance
    public static final int SCAN_INTERVAL = 5;
    public static final int PROJECTILE_INTERVAL = 2;
    public static final int MAX_MOBS = 32;

    // Safety
    public static final int MAX_PER_WORLD = 16;
    public static final double MAX_OWNER_DISTANCE = 40.0;

    private AegisStats() {
    }
}