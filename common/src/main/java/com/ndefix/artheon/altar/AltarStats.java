package com.ndefix.artheon.altar;

/** Balance numbers of the Ascension Altar. */
public final class AltarStats {

    /** XP levels spent for one Stardust. */
    public static final int LEVELS_PER_STARDUST = 1;
    /** Stardust gained by a Shift-click on the exchange button. */
    public static final int BULK_STARDUST = 5;
    /** Menu data is synchronized as a short, so this must stay below 32767. */
    public static final int MAX_STARDUST = 9999;

    private AltarStats() {
    }
}