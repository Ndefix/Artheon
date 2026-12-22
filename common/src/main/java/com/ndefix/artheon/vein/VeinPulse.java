package com.ndefix.artheon.vein;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.network.VeinPulsePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Server side of one pulse: scans around the player and sends the result to that player only.
 * The ore list is never sent to other players. Never loads chunks.
 * The packet is the vanilla ClientboundCustomPayloadPacket, so the same code works on Fabric and NeoForge;
 * only the payload type registration is loader specific.
 */
public final class VeinPulse {

    public enum Result {
        SENT(null),
        NOT_LOADED("not_loaded");

        private final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean isSuccess() {
            return this == SENT;
        }

        public String translationKey() {
            return "message." + Constants.MOD_ID + ".veinseekers_eye.fail." + key;
        }
    }

    /** found = number of highlighted ores (after the MAX_ORES limit). */
    public record Outcome(Result result, int found) {
    }

    private VeinPulse() {
    }

    public static Outcome cast(ServerLevel level, ServerPlayer player) {
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        if (!VeinScanner.isAreaLoaded(level, center, VeinStats.RADIUS)) {
            return new Outcome(Result.NOT_LOADED, 0);
        }

        List<BlockPos> ores = VeinScanner.scan(level, center);
        player.connection.send(new ClientboundCustomPayloadPacket(
                new VeinPulsePayload(center.x, center.y, center.z, ores)));

        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.9F);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 16, 0.4, 0.4, 0.4, 0.15);
        return new Outcome(Result.SENT, ores.size());
    }
}
