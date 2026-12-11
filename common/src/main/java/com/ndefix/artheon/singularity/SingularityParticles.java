package com.ndefix.artheon.singularity;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Vanilla particles spawned locally by every client. No network traffic.
 * Uses only Level#addParticle (no client classes), and addParticle already honours the player's particle setting.
 */
public final class SingularityParticles {

    private static final ParticleOptions SPARKLE = new DustColorTransitionOptions(
            new Vector3f(0.62F, 0.2F, 1.0F), new Vector3f(0.2F, 0.5F, 1.0F), 1.0F);

    private SingularityParticles() {
    }

    public static void tick(Level level, Vec3 center, SingularityPhase phase, float progress, int time, RandomSource random) {
        if (phase == SingularityPhase.DONE) {
            wave(level, center, progress, random);
            return;
        }

        float energy = switch (phase) {
            case CHARGE -> progress;
            case ACTIVE -> 1.0F;
            default -> 1.0F + progress;
        };

        // Inflow: PORTAL particles travel from their spawn point by the given offset, i.e. into the core.
        int inflow = 1 + Math.round(energy * 3.0F);
        for (int i = 0; i < inflow; i++) {
            double radius = 3.0 + random.nextDouble() * (SingularityStats.RADIUS - 3.0);
            double[] dir = randomDirection(random);
            level.addParticle(ParticleTypes.PORTAL,
                    center.x + dir[0] * radius, center.y + dir[1] * radius, center.z + dir[2] * radius,
                    -dir[0] * radius, -dir[1] * radius, -dir[2] * radius);
        }

        // Three spiral arms orbiting the core.
        double base = time * 0.35;
        double armRadius = 2.2 + 0.4 * Math.sin(time * 0.1) - 1.2 * Math.max(0.0, energy - 1.0);
        for (int arm = 0; arm < 3; arm++) {
            double angle = base + arm * (Math.PI * 2.0 / 3.0);
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            level.addParticle(ParticleTypes.END_ROD,
                    center.x + cos * armRadius, center.y + Math.sin(time * 0.2 + arm) * 0.6, center.z + sin * armRadius,
                    -sin * 0.12 - cos * 0.05, 0.0, cos * 0.12 - sin * 0.05);
        }

        // Violet to blue sparkles around the core.
        for (int i = 0; i < 2; i++) {
            double[] dir = randomDirection(random);
            double radius = 0.8 + random.nextDouble() * 1.4;
            level.addParticle(SPARKLE,
                    center.x + dir[0] * radius, center.y + dir[1] * radius, center.z + dir[2] * radius, 0.0, 0.0, 0.0);
        }
    }

    private static void wave(Level level, Vec3 center, float progress, RandomSource random) {
        if (progress > 0.6F) {
            return;
        }
        double radius = SingularityVisuals.waveRadius(progress);
        for (int i = 0; i < 16; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            level.addParticle(ParticleTypes.END_ROD,
                    center.x + cos * radius, center.y + (random.nextDouble() - 0.5) * 0.4, center.z + sin * radius,
                    cos * 0.35, 0.02, sin * 0.35);
        }
    }

    /** Uniformly distributed unit vector (uses only nextDouble). */
    private static double[] randomDirection(RandomSource random) {
        double y = random.nextDouble() * 2.0 - 1.0;
        double angle = random.nextDouble() * Math.PI * 2.0;
        double flat = Math.sqrt(1.0 - y * y);
        return new double[]{flat * Math.cos(angle), y, flat * Math.sin(angle)};
    }
}