package com.ndefix.artheon.singularity;

/** Every balance number of the Heart of Singularity in one place. */
public final class SingularityStats {

    // Lifecycle (ticks). CHARGE + ACTIVE = 120 ticks = 6 seconds of pulling.
    public static final int CHARGE_TICKS = 20;
    public static final int ACTIVE_TICKS = 100;
    public static final int COLLAPSE_TICKS = 15;
    public static final int DONE_TICKS = 20;

    public static final int COOLDOWN_TICKS = 35 * 20;

    // Ranges (blocks)
    public static final double RADIUS = 8.0;
    public static final double WAVE_RADIUS = 10.0;
    /** Mobs closer than this to the core are no longer pulled. */
    public static final double HORIZON_RADIUS = 1.25;

    // Pull
    public static final double MOB_MAX_SPEED = 0.45;
    public static final double ITEM_MAX_SPEED = 0.5;

    // Damage
    public static final int DAMAGE_INTERVAL = 20;
    public static final float PULSE_DAMAGE = 3.0F;
    public static final float WAVE_DAMAGE = 3.0F;
    public static final double WAVE_KNOCKBACK_MAX = 1.4;
    public static final double WAVE_KNOCKBACK_MIN = 0.5;

    // Slowness
    public static final int SLOW_DURATION = 30;
    public static final int SLOW_AMPLIFIER = 2;
    public static final int SLOW_REFRESH_INTERVAL = 10;

    // Performance
    public static final int SCAN_INTERVAL = 5;
    public static final int MAX_MOBS = 32;
    public static final int MAX_ITEMS = 64;
    public static final int MAX_ORBS = 32;

    // Safety
    public static final int MAX_PER_WORLD = 16;
    public static final double MAX_OWNER_DISTANCE = 32.0;
    public static final double SPAWN_DISTANCE = 3.5;
    public static final double MIN_SPAWN_DISTANCE = 1.5;

    public static final int AMBIENT_SOUND_INTERVAL = 40;

    private SingularityStats() {
    }
}