package com.ndefix.artheon.aegis;

import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.Ascension;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side logic of one dome: opening burst, barrier, projectile destruction and buffs.
 * Mob lists are rescanned every few ticks and reused in between, and all queries use the loaded-entity lookup,
 * so nothing here loads chunks.
 */
public final class AegisForces {

    private final AegisDomeEntity source;
    /** Players that already received the one-time Absorption (refreshing it would refill the shield every time). */
    private final Set<UUID> absorbed = new HashSet<>();

    private List<Mob> mobs = List.of();
    private boolean areaLoaded;
    private boolean needsScan = true;

    public AegisForces(AegisDomeEntity source) {
        this.source = source;
    }

    /** Throws every hostile mob inside the dome out of it. Called once, on the first tick. */
    public void burst(ServerLevel level) {
        Vec3 base = source.position();
        double radius = AegisStats.RADIUS;
        if (!SingularityTargeting.isAreaLoaded(level, base, radius)) {
            return;
        }

        List<Mob> targets = AegisTargeting.nearest(
                level.getEntitiesOfClass(Mob.class, scanBox(base, radius),
                        mob -> AegisTargeting.isHostile(mob) && AegisTargeting.isInside(mob, base)),
                base, AegisStats.MAX_MOBS);

        for (Mob mob : targets) {
            Vec3 pos = SingularityTargeting.centerOf(mob);
            double dx = pos.x - base.x;
            double dz = pos.z - base.z;
            double distance = Math.sqrt(dx * dx + dz * dz);
            double strength = Mth.clamp((radius - distance + AegisStats.BURST_MARGIN) / AegisStats.BURST_TRAVEL,
                    AegisStats.BURST_KNOCKBACK_MIN, AegisStats.BURST_KNOCKBACK_MAX);

            // knockback() expects the direction towards the attacker and pushes away from it.
            double towardsX = -dx;
            double towardsZ = -dz;
            if (distance < 1.0E-3) {
                double angle = source.getRandom().nextDouble() * Math.PI * 2.0;
                towardsX = Math.cos(angle);
                towardsZ = Math.sin(angle);
            }
            mob.knockback(strength, towardsX, towardsZ);
        }
    }

    public void tick(ServerLevel level, ServerPlayer owner, int age) {
        Vec3 base = source.position();
        if (age % AegisStats.BUFF_INTERVAL == 0) {
            buffPlayers(level, owner, base, age);
        }

        if (needsScan || age % AegisStats.SCAN_INTERVAL == 0) {
            scan(level, base);
            needsScan = false;
        }
        if (!areaLoaded) {
            return;
        }

        pushMobs(base);
        if (age % 20 == 0 && Ascension.isEquippedAscended(owner, ModItems.AEGIS_OF_THE_UNBROKEN)) {
            solarRetribution(level, owner, base);
        }
        if (age % AegisStats.PROJECTILE_INTERVAL == 0) {
            destroyProjectiles(level, base, owner);
        }
    }

    private void scan(ServerLevel level, Vec3 base) {
        double reach = AegisStats.RADIUS + AegisStats.SCAN_MARGIN;
        areaLoaded = SingularityTargeting.isAreaLoaded(level, base, reach);
        if (!areaLoaded) {
            mobs = List.of();
            return;
        }
        mobs = AegisTargeting.nearest(
                level.getEntitiesOfClass(Mob.class, scanBox(base, reach), AegisTargeting::isHostile),
                base, AegisStats.MAX_MOBS);
    }

    /** Soft wall: every hostile mob inside gets a horizontal push outwards, reduced by its knockback resistance. */
    private void pushMobs(Vec3 base) {
        double radiusSqr = AegisStats.RADIUS * AegisStats.RADIUS;
        for (Mob mob : mobs) {
            if (!mob.isAlive()) {
                continue;
            }
            Vec3 offset = SingularityTargeting.centerOf(mob).subtract(base);
            if (offset.y < -AegisStats.BELOW_BASE_TOLERANCE || offset.lengthSqr() >= radiusSqr) {
                continue;
            }
            double resistance = Mth.clamp(mob.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0, 1.0);
            double push = AegisStats.BARRIER_PUSH * (1.0 - resistance);
            if (push <= 0.0) {
                continue;
            }
            double horizontal = Math.sqrt(offset.x * offset.x + offset.z * offset.z);
            double dirX = horizontal > 1.0E-3 ? offset.x / horizontal : 1.0;
            double dirZ = horizontal > 1.0E-3 ? offset.z / horizontal : 0.0;
            mob.setDeltaMovement(mob.getDeltaMovement().add(dirX * push, 0.0, dirZ * push));
            mob.hasImpulse = true;
        }
    }

    /** Projectiles of hostile mobs that are inside the dome disappear (arrows, fireballs, wither skulls...). */
    /** Ascended: golden beams strike up to three hostile mobs near the dome. */
    private void solarRetribution(ServerLevel level, ServerPlayer owner, Vec3 base) {
        Vec3 origin = base.add(0.0, 3.0, 0.0);
        int struck = 0;
        for (Mob mob : mobs) {
            if (struck >= 3) {
                break;
            }
            if (!mob.isAlive() || !SingularityTargeting.hasLineOfSight(level, source, origin,
                    SingularityTargeting.centerOf(mob))) {
                continue;
            }
            smite(level, owner, base.add(0.0, AegisStats.RADIUS + 0.6, 0.0), mob);
            struck++;
        }
    }

    private void smite(ServerLevel level, ServerPlayer owner, Vec3 from, Mob mob) {
        Vec3 target = SingularityTargeting.centerOf(mob);
        AscensionEffectEntity.spawn(level, AscensionEffectType.SOLAR_BEAM, from, target.subtract(from), 1.0F, 12, owner);
        mob.hurt(level.damageSources().indirectMagic(source, owner), 7.0F);
        level.playSound(null, target.x, target.y, target.z, SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.8F, 1.9F);
    }

    private void destroyProjectiles(ServerLevel level, Vec3 base, ServerPlayer owner) {
        double radius = AegisStats.RADIUS;
        AABB box = new AABB(base.x - radius, base.y - AegisStats.BELOW_BASE_TOLERANCE, base.z - radius,
                base.x + radius, base.y + radius, base.z + radius);
        List<Projectile> projectiles = level.getEntitiesOfClass(Projectile.class, box,
                projectile -> AegisTargeting.isHostileProjectile(projectile)
                        && AegisTargeting.isInside(projectile, base));

        for (Projectile projectile : projectiles) {
            Vec3 pos = projectile.position();
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 4, 0.1, 0.1, 0.1, 0.05);
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 0.5F, 1.4F);
            if (projectile.getOwner() instanceof Mob shooter && shooter.isAlive()
                    && Ascension.isEquippedAscended(owner, ModItems.AEGIS_OF_THE_UNBROKEN)) {
                smite(level, owner, pos, shooter);
            }
            projectile.discard();
        }
    }

    private void buffPlayers(ServerLevel level, ServerPlayer owner, Vec3 base, int age) {
        int activeEnd = AegisPhase.ACTIVE.startTick() + AegisStats.ACTIVE_TICKS;
        int remaining = Math.max(20, activeEnd - age);
        int absorptionAmplifier = AegisStats.ABSORPTION_AMPLIFIER
                + UpgradeEffects.bonusLevels(owner, ModItems.AEGIS_OF_THE_UNBROKEN, UpgradeStat.ABSORPTION);

        int regeneration = UpgradeEffects.bonusLevels(owner, ModItems.AEGIS_OF_THE_UNBROKEN,
                UpgradeStat.REGENERATION);
        for (ServerPlayer player : level.players()) {
            if (!player.isAlive() || player.isSpectator() || !AegisTargeting.isInside(player, base)) {
                continue;
            }
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, remaining,
                    absorptionAmplifier, true, false, true), owner);
            if (regeneration > 0) {
                player.addEffect(new MobEffectInstance(MobEffects.REGENERATION, remaining,
                        regeneration - 1, true, false, true), owner);
            }
            if (absorbed.add(player.getUUID())) {
                player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, remaining,
                        absorptionAmplifier, true, false, true), owner);
            }
        }
    }

    private static AABB scanBox(Vec3 base, double radius) {
        return new AABB(base.x - radius, base.y - AegisStats.BELOW_BASE_TOLERANCE - 2.0, base.z - radius,
                base.x + radius, base.y + radius, base.z + radius);
    }
}