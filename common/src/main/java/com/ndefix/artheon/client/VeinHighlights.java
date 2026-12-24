package com.ndefix.artheon.client;

import com.ndefix.artheon.network.VeinPulsePayload;
import com.ndefix.artheon.vein.VeinStats;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.List;

/**
 * Client-only state of the last Veinseeker's Eye pulse (one at a time; a new pulse replaces the old one).
 * Times are real milliseconds, so the animation is smooth without partial ticks.
 * Call start() on the client main thread only. Never reference from server-side code.
 */
public final class VeinHighlights {

    public static final long TICK_MS = 50L;

    public static final class Pulse {
        public final ResourceKey<Level> dimension;
        public final double x;
        public final double y;
        public final double z;
        public final long startMillis;
        public final BlockPos[] positions;
        /** The block that stood at each position when the pulse arrived. A highlight disappears when it changes (mined). */
        public final Block[] blocks;
        /** Distance from the origin to the centre of each block. */
        public final float[] distances;
        public final int radius;
        public final int durationTicks;
        public final boolean ascended;

        private Pulse(ResourceKey<Level> dimension, double x, double y, double z, long startMillis,
                      BlockPos[] positions, Block[] blocks, float[] distances, VeinPulsePayload.Style style) {
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
            this.startMillis = startMillis;
            this.positions = positions;
            this.blocks = blocks;
            this.distances = distances;
            this.radius = style.radius();
            this.durationTicks = style.durationTicks();
            this.ascended = style.ascended();
        }
    }

    private static Pulse current;

    private VeinHighlights() {
    }

    public static void start(VeinPulsePayload payload) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            current = null;
            return;
        }

        List<BlockPos> ores = payload.ores();
        BlockPos[] positions = ores.toArray(new BlockPos[0]);
        Block[] blocks = new Block[positions.length];
        float[] distances = new float[positions.length];
        for (int i = 0; i < positions.length; i++) {
            BlockPos pos = positions[i];
            blocks[i] = level.getBlockState(pos).getBlock();
            double dx = pos.getX() + 0.5 - payload.x();
            double dy = pos.getY() + 0.5 - payload.y();
            double dz = pos.getZ() + 0.5 - payload.z();
            distances[i] = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        }
        current = new Pulse(level.dimension(), payload.x(), payload.y(), payload.z(), Util.getMillis(),
                positions, blocks, distances, payload.style());
    }

    /** The active pulse, or null when there is none, it has expired or the player is in another dimension. */
    public static Pulse current() {
        Pulse pulse = current;
        if (pulse == null) {
            return null;
        }
        ClientLevel level = Minecraft.getInstance().level;
        long age = Util.getMillis() - pulse.startMillis;
        if (level == null || !level.dimension().equals(pulse.dimension)
                || age > pulse.durationTicks * TICK_MS) {
            current = null;
            return null;
        }
        return pulse;
    }
}
