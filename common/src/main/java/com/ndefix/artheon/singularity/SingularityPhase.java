package com.ndefix.artheon.singularity;

public enum SingularityPhase {
    CHARGE(SingularityStats.CHARGE_TICKS),
    ACTIVE(SingularityStats.ACTIVE_TICKS),
    COLLAPSE(SingularityStats.COLLAPSE_TICKS),
    DONE(SingularityStats.DONE_TICKS);

    private final int duration;

    SingularityPhase(int duration) {
        this.duration = duration;
    }

    public int duration() {
        return duration;
    }

    public int startTick() {
        int start = 0;
        for (SingularityPhase phase : values()) {
            if (phase == this) {
                return start;
            }
            start += phase.duration;
        }
        return start;
    }

    public static int totalTicks() {
        int total = 0;
        for (SingularityPhase phase : values()) {
            total += phase.duration;
        }
        return total;
    }

    public static SingularityPhase forAge(int age) {
        int end = 0;
        for (SingularityPhase phase : values()) {
            end += phase.duration;
            if (age < end) {
                return phase;
            }
        }
        return DONE;
    }

    public static SingularityPhase byId(int id) {
        SingularityPhase[] all = values();
        return all[Math.max(0, Math.min(id, all.length - 1))];
    }
}