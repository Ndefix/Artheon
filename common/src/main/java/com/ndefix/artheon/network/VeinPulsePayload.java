package com.ndefix.artheon.network;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.vein.VeinStats;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/**
 * Server-to-client: origin of a Veinseeker's Eye pulse and the positions of the ores found.
 * Sent only to the player who used the artifact. At most VeinStats.MAX_ORES positions.
 */
public record VeinPulsePayload(double x, double y, double z, List<BlockPos> ores) implements CustomPacketPayload {

    public static final Type<VeinPulsePayload> TYPE =
            new Type<>(Constants.id("vein_pulse"));

    public static final StreamCodec<ByteBuf, VeinPulsePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, VeinPulsePayload::x,
            ByteBufCodecs.DOUBLE, VeinPulsePayload::y,
            ByteBufCodecs.DOUBLE, VeinPulsePayload::z,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(VeinStats.MAX_ORES)), VeinPulsePayload::ores,
            VeinPulsePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
