package com.ndefix.artheon.teleport;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Server-driven vanilla particles and sounds; the server broadcasts them to nearby players. */
public final class AnchorEffects {

    private AnchorEffects() {
    }

    public static void playSaved(ServerLevel level, Vec3 pos) {
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.2F);
        level.sendParticles(ParticleTypes.ENCHANT, pos.x, pos.y + 1.0, pos.z, 30, 0.4, 0.8, 0.4, 0.5);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.2, pos.z, 8, 0.3, 0.1, 0.3, 0.05);
    }

    public static void playCleared(ServerLevel level, Vec3 pos) {
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.SMOKE, pos.x, pos.y + 1.0, pos.z, 12, 0.3, 0.5, 0.3, 0.02);
    }

    public static void playDeparture(ServerLevel level, Vec3 pos) {
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7F, 1.3F);
        level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y + 1.0, pos.z, 40, 0.3, 0.8, 0.3, 0.3);
    }

    public static void playArrival(ServerLevel level, Vec3 pos) {
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.CHORUS_FRUIT_TELEPORT, SoundSource.PLAYERS, 1.0F, 1.0F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.x, pos.y + 1.0, pos.z, 40, 0.3, 0.8, 0.3, 0.1);
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y + 0.2, pos.z, 8, 0.3, 0.1, 0.3, 0.05);
    }

    public static void playDenied(ServerLevel level, Vec3 pos) {
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.8F, 1.0F);
    }
}