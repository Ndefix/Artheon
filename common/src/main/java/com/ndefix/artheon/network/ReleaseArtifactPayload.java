package com.ndefix.artheon.network;

import com.ndefix.artheon.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client-to-server: the activation key of a hold artifact went up. "cancelled" means the player did not let go on
 * purpose (a screen opened, death), so the server must not loose the arrow.
 */
public record ReleaseArtifactPayload(boolean cancelled) implements CustomPacketPayload {

    public static final ReleaseArtifactPayload RELEASED = new ReleaseArtifactPayload(false);
    public static final ReleaseArtifactPayload CANCELLED = new ReleaseArtifactPayload(true);

    public static final CustomPacketPayload.Type<ReleaseArtifactPayload> TYPE =
            new CustomPacketPayload.Type<>(Constants.id("release_artifact"));

    public static final StreamCodec<ByteBuf, ReleaseArtifactPayload> STREAM_CODEC =
            ByteBufCodecs.BOOL.map(ReleaseArtifactPayload::new, ReleaseArtifactPayload::cancelled);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}