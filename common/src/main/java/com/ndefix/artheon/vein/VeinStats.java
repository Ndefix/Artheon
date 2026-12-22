package com.ndefix.artheon.vein;

/** Every balance number of the Veinseeker's Eye in one place. */
public final class VeinStats {

    public static final int COOLDOWN_TICKS = 45 * 20;

    /** Radius of the scan sphere around the player, in blocks, in every direction (forward, back, up, down, sideways). */
    public static final int RADIUS = 15;
    /** Hard limit of highlighted ores per pulse (the nearest ones win). It is also the limit of the network packet. */
    public static final int MAX_ORES = 256;

    // Visuals (ticks). Only the client renderer reads these.
    /** Time the wave needs to grow from the player to RADIUS. Ores light up when the wave reaches them. */
    public static final int WAVE_TICKS = 16;
    /** Total time the highlights stay visible, counted from the moment the pulse is received. */
    public static final int HIGHLIGHT_TICKS = 12 * 20;
    /** The last part of HIGHLIGHT_TICKS in which the highlights fade out. */
    public static final int FADE_TICKS = 30;

    private VeinStats() {
    }
}
