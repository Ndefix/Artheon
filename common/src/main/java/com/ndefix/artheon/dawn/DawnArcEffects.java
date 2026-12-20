package com.ndefix.artheon.dawn;

import net.minecraft.core.particles.DustColorTransitionOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * Vanilla particles and sounds of the Arc of the Dawn. Kept deliberately sparse: END_ROD lives for about three
 * seconds, so it is used rarely; the small dust sparks fade quickly. The client methods use Level#addParticle
 * only (no client classes; it honours the player's particle setting). The server methods are broadcast to
 * nearby players.
 */
public final class DawnArcEffects {

    /** Light gold fading to light blue. */
    private static final ParticleOptions SPARKLE = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.85F, 0.45F), new Vector3f(0.45F, 0.75F, 1.0F), 1.0F);
    /** The same, smaller: for the trail and the impacts. */
    private static final ParticleOptions SPARK = new DustColorTransitionOptions(
            new Vector3f(1.0F, 0.85F, 0.45F), new Vector3f(0.45F, 0.75F, 1.0F), 0.6F);

    private DawnArcEffects() {
    }

    /** Client, every tick while the bow is drawn: a little light flows into the string. */
    public static void charge(Level level, Vec3 nock, float fraction, int time, RandomSource random) {
        if (time % 3 == 0) {
            int inflow = fraction >= 0.5F ? 2 : 1;
            for (int i = 0; i < inflow; i++) {
                Vec3 dir = randomDirection(random);
                double radius = 0.4 + random.nextDouble() * (0.2 + 0.3 * fraction);
                // END_ROD loses about 9% of its speed per tick, so this velocity brings it to the nock.
                level.addParticle(ParticleTypes.END_ROD,
                        nock.x + dir.x * radius, nock.y + dir.y * radius, nock.z + dir.z * radius,
                        -dir.x * radius * 0.09, -dir.y * radius * 0.09, -dir.z * radius * 0.09);
            }
        }
        if (time % 2 == 0) {
            Vec3 spark = randomDirection(random).scale(0.15 + 0.2 * fraction);
            level.addParticle(SPARK, nock.x + spark.x, nock.y + spark.y, nock.z + spark.z, 0.0, 0.0, 0.0);
        }
        if (fraction >= 1.0F && time % 8 == 0) {
            for (int i = 0; i < 3; i++) {
                Vec3 dir = randomDirection(random);
                level.addParticle(ParticleTypes.END_ROD, nock.x, nock.y, nock.z,
                        dir.x * 0.1, dir.y * 0.1, dir.z * 0.1);
            }
        }
    }

    /** Client, every tick of an arrow in flight: one or two small sparks somewhere along the path of this tick. */
    public static void trail(Level level, Vec3 from, Vec3 to, float power, RandomSource random) {
        int sparks = power >= 0.7F ? 2 : 1;
        double spread = 0.1 + 0.2 * power;
        for (int i = 0; i < sparks; i++) {
            Vec3 p = from.lerp(to, random.nextDouble());
            level.addParticle(SPARK,
                    p.x + (random.nextDouble() - 0.5) * spread,
                    p.y + (random.nextDouble() - 0.5) * spread,
                    p.z + (random.nextDouble() - 0.5) * spread, 0.0, 0.0, 0.0);
        }
    }

    /** Server: the arrow leaves the bow. */
    public static void muzzle(ServerLevel level, Vec3 pos, float power) {
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1.0F, 1.5F - 0.7F * power);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                0.8F, 1.0F + 0.6F * power);
        if (power >= 0.99F) {
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 3 + Math.round(power * 5.0F),
                0.15, 0.15, 0.15, 0.06);
    }

    /** Server: the arrow passes through a mob. */
    public static void hit(ServerLevel level, Vec3 pos, float power) {
        level.sendParticles(ParticleTypes.CRIT, pos.x, pos.y, pos.z, 3 + Math.round(power * 4.0F), 0.2, 0.3, 0.2, 0.25);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** Server: the arrow ends (block or last pierced mob). The burst grows a little with the power. */
    public static void impact(ServerLevel level, Vec3 pos, float power) {
        level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 3 + Math.round(power * 6.0F),
                0.2, 0.2, 0.2, 0.06 + 0.06 * power);
        level.sendParticles(SPARK, pos.x, pos.y, pos.z, 2 + Math.round(power * 2.0F), 0.3, 0.3, 0.3, 0.05);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS,
                0.7F, 1.8F - 0.6F * power);
    }

    /** Uniformly distributed unit vector. */
    private static Vec3 randomDirection(RandomSource random) {
        return new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
    }
}