package com.ndefix.artheon.singularity;

import net.minecraft.util.Mth;

/** Animation curves shared by the renderer, the particles and the server-side pull strength. */
public final class SingularityVisuals {

    public static final float CORE_RADIUS = 0.6F;

    private SingularityVisuals() {
    }

    public static float easeOut(float t) {
        float inv = 1.0F - t;
        return 1.0F - inv * inv;
    }

    public static float easeIn(float t) {
        return t * t * t;
    }

    public static float coreRadius(SingularityPhase phase, float progress, float time) {
        return switch (phase) {
            case CHARGE -> 0.12F + (CORE_RADIUS - 0.12F) * easeOut(progress);
            case ACTIVE -> CORE_RADIUS + 0.04F * Mth.sin(time * 0.4F);
            case COLLAPSE -> CORE_RADIUS * (1.0F - easeIn(progress));
            case DONE -> 0.0F;
        };
    }

    /** 0..1 factor for ring size and brightness. */
    public static float ringEnergy(SingularityPhase phase, float progress) {
        return switch (phase) {
            case CHARGE -> progress;
            case ACTIVE -> 1.0F;
            case COLLAPSE -> 1.0F - easeIn(progress);
            case DONE -> 0.0F;
        };
    }

    /** Extra rotation (radians) added on top of the constant spin so the rings whirl faster while collapsing. */
    public static float extraSpin(SingularityPhase phase, float progress) {
        return phase == SingularityPhase.COLLAPSE ? 8.0F * easeIn(progress) : 0.0F;
    }

    public static float pullStrength(SingularityPhase phase, float progress) {
        return switch (phase) {
            case CHARGE -> progress;
            case ACTIVE -> 1.0F;
            case COLLAPSE -> 1.0F - 0.7F * progress;
            case DONE -> 0.0F;
        };
    }

    public static float waveRadius(float progress) {
        return (float) SingularityStats.WAVE_RADIUS * easeOut(progress);
    }

    public static float waveAlpha(float progress) {
        return 1.0F - progress;
    }
    /** Short brightness boost after each damage pulse; age is the entity tick count. Decays over 6 ticks. */
    public static float pulseFlash(int age, float partialTick) {
        int activeEnd = SingularityStats.CHARGE_TICKS + SingularityStats.ACTIVE_TICKS;
        if (age < SingularityStats.CHARGE_TICKS || age > activeEnd + 6) {
            return 0.0F;
        }
        float sincePulse = (age - SingularityStats.CHARGE_TICKS) % SingularityStats.DAMAGE_INTERVAL + partialTick;
        return Math.max(0.0F, 1.0F - sincePulse / 6.0F);
    }

    /** Bright flash: builds up at the end of the collapse and fades right after the wave is released. */
    public static float flash(SingularityPhase phase, float progress) {
        return switch (phase) {
            case COLLAPSE -> Math.max(0.0F, (progress - 0.7F) / 0.3F);
            case DONE -> Math.max(0.0F, 1.0F - progress / 0.2F);
            default -> 0.0F;
        };
    }
}