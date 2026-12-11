package com.ndefix.artheon.seal;

public enum BladeSealPhase {
    APPEAR(BladeSealStats.APPEAR_TICKS),
    ACTIVE(BladeSealStats.ACTIVE_TICKS),
    FADE(BladeSealStats.FADE_TICKS);

    private final int duration;

    BladeSealPhase(int duration) {
        this.duration = duration;
    }

    public int duration() {
        return duration;
    }

    public int startTick() {
        int start = 0;
        for (BladeSealPhase phase : values()) {
            if (phase == this) {
                return start;
            }
            start += phase.duration;
        }
        return start;
    }

    public static int totalTicks() {
        int total = 0;
        for (BladeSealPhase phase : values()) {
            total += phase.duration;
        }
        return total;
    }

    public static BladeSealPhase forAge(int age) {
        int end = 0;
        for (BladeSealPhase phase : values()) {
            end += phase.duration;
            if (age < end) {
                return phase;
            }
        }
        return FADE;
    }

    public static BladeSealPhase byId(int id) {
        BladeSealPhase[] all = values();
        return all[Math.max(0, Math.min(id, all.length - 1))];
    }
}