package com.ndefix.artheon.ascension;

/** Visual (and sometimes damaging) effects of the ascended abilities. */
public enum AscensionEffectType {
    ASCEND,
    RIFT_ECHO,
    RIFT_BURST,
    SUPERNOVA,
    JUDGEMENT,
    AEGIS_CROWN,
    SOLAR_BEAM,
    TEMPEST,
    SUNBURST,
    ALL_SEEING;

    public static AscensionEffectType byId(int id) {
        AscensionEffectType[] all = values();
        return all[Math.max(0, Math.min(id, all.length - 1))];
    }
}
