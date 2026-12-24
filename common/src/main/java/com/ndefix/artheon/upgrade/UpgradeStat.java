package com.ndefix.artheon.upgrade;

import com.ndefix.artheon.Constants;

import java.util.Locale;

/** What a branch changes. */
public enum UpgradeStat {
    /** Shorter cooldown: the branch value is the fraction removed from it. */
    COOLDOWN(Format.PERCENT_LESS),
    /** More damage: the branch value is the fraction added to it. */
    DAMAGE(Format.PERCENT_MORE),
    /** Extra levels of the Absorption effect. */
    ABSORPTION(Format.FLAT),
    /** Extra radius in blocks. */
    RADIUS(Format.FLAT),
    /** Seconds of Slowness applied by a hit. */
    SLOW(Format.FLAT),
    /** Level of the Regeneration effect. */
    REGENERATION(Format.FLAT),
    /** Extra chain targets. */
    TARGETS(Format.FLAT),
    /** Extra pierced mobs. */
    PIERCE(Format.FLAT),
    /** Seconds of protection after a teleport. */
    WARD(Format.FLAT),
    /** Seconds of speed after a teleport. */
    SPEED(Format.FLAT),
    /** Extra seconds of highlight. */
    DURATION(Format.FLAT);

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
