package com.ndefix.artheon.registry;

import com.mojang.serialization.Codec;
import com.ndefix.artheon.component.AnchorLocation;
import com.ndefix.artheon.component.ArtifactUpgrades;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.codec.ByteBufCodecs;

public final class ModDataComponents {

    /** The remembered position. Absent when nothing is saved. */
    public static final DataComponentType<AnchorLocation> ANCHOR_LOCATION = DataComponentType.<AnchorLocation>builder()
            .persistent(AnchorLocation.CODEC)
            .networkSynchronized(AnchorLocation.STREAM_CODEC)
            .build();

    /** Level game time at which the anchor becomes usable again. */
    public static final DataComponentType<Long> READY_AT_TICK = DataComponentType.<Long>builder()
            .persistent(Codec.LONG)
            .networkSynchronized(ByteBufCodecs.VAR_LONG)
            .build();

    /** Purchased upgrade levels of an artifact. Absent when nothing was bought. */
    public static final DataComponentType<ArtifactUpgrades> ARTIFACT_UPGRADES = DataComponentType.<ArtifactUpgrades>builder()
            .persistent(ArtifactUpgrades.CODEC)
            .networkSynchronized(ArtifactUpgrades.STREAM_CODEC)
            .build();

    /** Departure point of the ascended anchor's rift. */
    public static final DataComponentType<AnchorLocation> RIFT_ECHO = DataComponentType.<AnchorLocation>builder()
            .persistent(AnchorLocation.CODEC)
            .networkSynchronized(AnchorLocation.STREAM_CODEC)
            .build();

    /** Game time at which the rift closes. */
    public static final DataComponentType<Long> RIFT_ECHO_UNTIL = DataComponentType.<Long>builder()
            .persistent(Codec.LONG)
            .networkSynchronized(ByteBufCodecs.VAR_LONG)
            .build();

    private ModDataComponents() {
    }
}