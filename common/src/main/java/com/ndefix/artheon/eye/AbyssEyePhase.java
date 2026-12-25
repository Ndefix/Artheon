package com.ndefix.artheon.eye;

public enum AbyssEyePhase {
    SUMMON,
    OPENING,
    ACTIVE,
    FINALE,
    CLOSING;

    /** The ACTIVE phase depends on upgrades, so its length is passed in. */
    public int duration(int activeTicks) {
        return switch (this) {
            case SUMMON -> AbyssEyeStats.SUMMON_TICKS;
            case OPENING -> AbyssEyeStats.OPENING_TICKS;
            case ACTIVE -> activeTicks;
            case FINALE -> AbyssEyeStats.FINALE_TICKS;
            case CLOSING -> AbyssEyeStats.CLOSING_TICKS;
        };
    }

    public static int totalTicks(int activeTicks) {
        int total = 0;
        for (AbyssEyePhase phase : values()) {
            total += phase.duration(activeTicks);
        }
        return total;
    }

    public static AbyssEyePhase forAge(int age, int activeTicks) {
        int end = 0;
        for (AbyssEyePhase phase : values()) {
            end += phase.duration(activeTicks);
            if (age < end) {
                return phase;
            }
        }
        return CLOSING;
    }

    public static AbyssEyePhase byId(int id) {
        AbyssEyePhase[] all = values();
        return all[Math.max(0, Math.min(id, all.length - 1))];
    }
}
