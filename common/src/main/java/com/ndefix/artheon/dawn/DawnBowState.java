package com.ndefix.artheon.dawn;

public enum DawnBowState {
    DRAW,
    FIRED,
    CANCELLED;

    public static DawnBowState byId(int id) {
        DawnBowState[] all = values();
        return all[Math.max(0, Math.min(id, all.length - 1))];
    }
}