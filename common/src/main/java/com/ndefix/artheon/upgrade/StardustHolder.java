package com.ndefix.artheon.upgrade;

import net.minecraft.world.entity.player.Player;

/** Implemented by Player through MixinPlayer. Stardust is the currency of the Ascension Altar. */
public interface StardustHolder {

    /** Persistent NBT key on the player. Do not change after worlds exist. */
    String NBT_KEY = "artheon_stardust";

    int artheon$getStardust();

    void artheon$setStardust(int amount);

    static StardustHolder of(Player player) {
        return (StardustHolder) player;
    }
}