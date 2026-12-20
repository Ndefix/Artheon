package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.Constants;

import java.util.Locale;

/** What a branch changes. Each stat is applied in exactly one place (see UpgradeEffects). */
public enum UpgradeStat {
    /** Shorter cooldown: the branch value is the fraction removed from it. */
    COOLDOWN(Format.PERCENT_LESS),
    /** More damage: the branch value is the fraction added to it. */
    DAMAGE(Format.PERCENT_MORE),
    /** Extra levels of the Absorption effect (flat). */
    ABSORPTION(Format.FLAT);

    private enum Format {
        PERCENT_LESS, PERCENT_MORE, FLAT
    }

    private final Format format;

    UpgradeStat(Format format) {
        this.format = format;
    }

    /** Translation key of "Cooldown %s" style lines. */
    public String translationKey() {
        return "upgrade." + Constants.MOD_ID + ".stat." + name().toLowerCase(Locale.ROOT);
    }

    public String formatValue(double value) {
        return switch (format) {
            case PERCENT_LESS -> "-" + Math.round(value * 100.0) + "%";
            case PERCENT_MORE -> "+" + Math.round(value * 100.0) + "%";
            case FLAT -> "+" + Math.round(value);
        };
    }
}