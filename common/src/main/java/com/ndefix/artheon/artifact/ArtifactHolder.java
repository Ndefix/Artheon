package com.ndefix.artheon.artifact;

import net.minecraft.world.entity.player.Player;

/** Implemented by Player through MixinPlayer. */
public interface ArtifactHolder {

    ArtifactContainer artheon$getArtifactContainer();

    static ArtifactContainer containerOf(Player player) {
        return ((ArtifactHolder) player).artheon$getArtifactContainer();
    }
}