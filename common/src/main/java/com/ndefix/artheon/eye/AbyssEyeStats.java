package com.ndefix.artheon.eye;

/** Every balance number of the Eye of the Abyss in one place. */
public final class AbyssEyeStats {

    // Lifecycle (ticks).
    public static final int SUMMON_TICKS = 24;
    public static final int OPENING_TICKS = 16;
    public static final int ACTIVE_TICKS = 200;
    public static final int FINALE_TICKS = 36;
    public static final int CLOSING_TICKS = 20;

    public static final int COOLDOWN_TICKS = 60 * 20;

    // Targeting
    public static final double RANGE = 20.0;
    /** Extra line-of-sight ray casts allowed on top of the wanted number of targets. */
    public static final int EXTRA_LOS_TESTS = 7;

    // Gaze beam
    public static final int SHOT_INTERVAL = 20;
    /** Telegraph time between locking on a mob and firing. */
    public static final int LOCK_TICKS = 8;
    public static final int RETRY_TICKS = 5;
    public static final float BEAM_DAMAGE = 7.0F;
    /** Damage of each lesser eye (ascended only). */
    public static final float SIDE_BEAM_DAMAGE = 4.0F;

    // Finale
    /** Tick of the FINALE phase at which the volley is fired. */
    public static final int FINALE_FIRE_TICK = 24;
    public static final float FINALE_DAMAGE = 14.0F;
    public static final int FINALE_MAX_TARGETS = 8;

    public static final int BEAM_LIFETIME = 8;
    public static final int FINALE_BEAM_LIFETIME = 12;

    public static final int MAX_PER_WORLD = 16;

    private AbyssEyeStats() {
    }
}
