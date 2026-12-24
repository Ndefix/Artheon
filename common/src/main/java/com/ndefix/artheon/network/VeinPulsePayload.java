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
 * Server-to-client: origin of a Veinseeker's Eye pulse, its upgraded parameters and the ores found.
 * Sent only to the player who used the artifact. At most VeinStats.MAX_ORES positions.
 */
public record VeinPulsePayload(double x, double y, double z, Style style, List<BlockPos> ores)
        implements CustomPacketPayload {

    /** Grouped because StreamCodec.composite accepts at most six fields in 1.21.1. */
    public record Style(int radius, int durationTicks, boolean ascended) {

        public static final StreamCodec<ByteBuf, Style> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Style::radius,
                ByteBufCodecs.VAR_INT, Style::durationTicks,
                ByteBufCodecs.BOOL, Style::ascended,
                Style::new);
    }

    public static final Type<VeinPulsePayload> TYPE =
            new Type<>(Constants.id("vein_pulse"));

    public static final StreamCodec<ByteBuf, VeinPulsePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, VeinPulsePayload::x,
            ByteBufCodecs.DOUBLE, VeinPulsePayload::y,
            ByteBufCodecs.DOUBLE, VeinPulsePayload::z,
            Style.STREAM_CODEC, VeinPulsePayload::style,
            BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(VeinStats.MAX_ORES)), VeinPulsePayload::ores,
            VeinPulsePayload::new
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
