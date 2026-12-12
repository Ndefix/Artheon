package com.ndefix.artheon.aegis;

public enum AegisPhase {
    APPEAR(AegisStats.APPEAR_TICKS),
    ACTIVE(AegisStats.ACTIVE_TICKS),
    FADE(AegisStats.FADE_TICKS);

    private final int duration;

    AegisPhase(int duration) {
        this.duration = duration;
    }

    public int duration() {
        return duration;
    }

    public int startTick() {
        int start = 0;
        for (AegisPhase phase : values()) {
            if (phase == this) {
                return start;
            }
            start += phase.duration;
        }
        return start;
    }

    public static int totalTicks() {
        int total = 0;
        for (AegisPhase phase : values()) {
            total += phase.duration;
        }
        return total;
    }

    public static AegisPhase forAge(int age) {
        int end = 0;
        for (AegisPhase phase : values()) {
            end += phase.duration;
            if (age < end) {
                return phase;
            }
        }
        return FADE;
    }

    public static AegisPhase byId(int id) {
        AegisPhase[] all = values();
        return all[Math.max(0, Math.min(id, all.length - 1))];
    }
}