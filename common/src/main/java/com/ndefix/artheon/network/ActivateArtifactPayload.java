package com.ndefix.artheon.network;

import com.ndefix.artheon.Constants;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client-to-server request to activate the artifact in the artifact slot. Carries no data on purpose. */
public record ActivateArtifactPayload() implements CustomPacketPayload {

    public static final ActivateArtifactPayload INSTANCE = new ActivateArtifactPayload();

    public static final CustomPacketPayload.Type<ActivateArtifactPayload> TYPE =
            new CustomPacketPayload.Type<>(Constants.id("activate_artifact"));

    public static final StreamCodec<ByteBuf, ActivateArtifactPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}