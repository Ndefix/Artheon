package com.ndefix.artheon.singularity;

import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Server-side physics of one singularity. Entity lists are rescanned every few ticks and reused in between,
 * and all queries use the loaded-entity lookup, so nothing here loads chunks.
 */
public final class SingularityForces {

    private final SingularityEntity source;

    private List<Mob> mobs = List.of();
    private List<ItemEntity> items = List.of();
    private List<ExperienceOrb> orbs = List.of();
    private boolean areaLoaded;
    private boolean needsScan = true;
    /** Extra blocks from the Event Horizon branch. */
    private double radiusBonus;

    public SingularityForces(SingularityEntity source) {
        this.source = source;
    }

    public void tick(ServerLevel level, ServerPlayer owner, int age, float strength) {
        this.radiusBonus = UpgradeEffects.total(
                UpgradeEffects.equipped(owner, ModItems.HEART_OF_SINGULARITY), UpgradeStat.RADIUS);
        Vec3 center = SingularityTargeting.centerOf(source);
        if (needsScan || age % SingularityStats.SCAN_INTERVAL == 0) {
            scan(level, owner, center);
            needsScan = false;
        }
        if (!areaLoaded || strength <= 0.0F) {
            return;
        }

        boolean refreshSlow = age % SingularityStats.SLOW_REFRESH_INTERVAL == 0;
        double reach = SingularityStats.RADIUS + radiusBonus;
        double maxDistanceSqr = reach * reach * 1.44;

        for (Mob mob : mobs) {
            if (!mob.isAlive()) {
                continue;
            }
            Vec3 pos = SingularityTargeting.centerOf(mob);
            if (pos.subtract(center).lengthSqr() > maxDistanceSqr) {
                continue;
            }
            pullMob(mob, pos, center, strength);
            if (refreshSlow) {
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                        SingularityStats.SLOW_DURATION, SingularityStats.SLOW_AMPLIFIER, false, false, false), owner);
            }
        }

        Vec3 collector = owner.position().add(0.0, owner.getBbHeight() * 0.4, 0.0);
        for (ItemEntity item : items) {
            if (item.isAlive()) {
                pullToward(item, collector, strength);
            }
        }
        for (ExperienceOrb orb : orbs) {
            if (orb.isAlive()) {
                pullToward(orb, collector, strength);
            }
        }
    }

    /** Damage pulse on every visible mob in range. */
    public void pulse(ServerLevel level, ServerPlayer owner) {
        if (!areaLoaded) {
            return;
        }
        Vec3 center = SingularityTargeting.centerOf(source);
        DamageSource damage = SingularityDamage.create(level, source, owner);
        float amount = SingularityStats.PULSE_DAMAGE * UpgradeEffects.damageMultiplier(owner, ModItems.HEART_OF_SINGULARITY);
        double reach = SingularityStats.RADIUS + radiusBonus;
        double maxDistanceSqr = reach * reach * 1.44;

        for (Mob mob : mobs) {
            if (!mob.isAlive()) {
                continue;
            }
            Vec3 pos = SingularityTargeting.centerOf(mob);
            if (pos.subtract(center).lengthSqr() > maxDistanceSqr
                    || !SingularityTargeting.hasLineOfSight(level, source, center, pos)) {
                continue;
            }
            mob.hurt(damage, amount);

            level.sendParticles(ParticleTypes.PORTAL, pos.x, pos.y, pos.z, 6, 0.3, 0.4, 0.3, 0.2);
        }
    }

    /** One-shot gravitational wave: damage plus knockback that respects knockback resistance. */
    public void wave(ServerLevel level, ServerPlayer owner) {
        Vec3 center = SingularityTargeting.centerOf(source);
        double radius = SingularityStats.WAVE_RADIUS + radiusBonus;
        if (!SingularityTargeting.isAreaLoaded(level, center, radius)) {
            return;
        }

        AABB box = AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0);
        List<Mob> targets = nearest(
                level.getEntitiesOfClass(Mob.class, box, mob -> SingularityTargeting.isValidMob(mob, center, radius)),
                center, SingularityStats.MAX_MOBS);
        DamageSource damage = SingularityDamage.create(level, source, owner);
        float amount = SingularityStats.WAVE_DAMAGE * UpgradeEffects.damageMultiplier(owner, ModItems.HEART_OF_SINGULARITY);

        for (Mob mob : targets) {
            Vec3 pos = SingularityTargeting.centerOf(mob);
            if (!SingularityTargeting.hasLineOfSight(level, source, center, pos)) {
                continue;
            }
            double falloff = Math.max(0.0, 1.0 - pos.subtract(center).length() / radius);
            double knockback = SingularityStats.WAVE_KNOCKBACK_MIN
                    + (SingularityStats.WAVE_KNOCKBACK_MAX - SingularityStats.WAVE_KNOCKBACK_MIN) * falloff;

            mob.hurt(damage, amount);
            if (mob.isAlive()) {

                // knockback() expects the direction towards the attacker and pushes away from it.
                mob.knockback(knockback, center.x - pos.x, center.z - pos.z);
            }
        }
    }

    private void scan(ServerLevel level, ServerPlayer owner, Vec3 center) {
        double radius = SingularityStats.RADIUS + radiusBonus;
        areaLoaded = SingularityTargeting.isAreaLoaded(level, center, radius);
        if (!areaLoaded) {
            mobs = List.of();
            items = List.of();
            orbs = List.of();
            return;
        }

        AABB box = AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0);
        double radiusSqr = radius * radius;

        mobs = nearest(level.getEntitiesOfClass(Mob.class, box,
                mob -> SingularityTargeting.isValidMob(mob, center, radius)), center, SingularityStats.MAX_MOBS);
        items = nearest(level.getEntitiesOfClass(ItemEntity.class, box,
                item -> SingularityTargeting.centerOf(item).subtract(center).lengthSqr() <= radiusSqr
                        && SingularityTargeting.isPullableItem(item, owner.getUUID())), center, SingularityStats.MAX_ITEMS);
        orbs = nearest(level.getEntitiesOfClass(ExperienceOrb.class, box,
                orb -> SingularityTargeting.centerOf(orb).subtract(center).lengthSqr() <= radiusSqr
                        && SingularityTargeting.isPullableOrb(orb, owner, level)), center, SingularityStats.MAX_ORBS);
    }

    private static void pullMob(Mob mob, Vec3 mobPos, Vec3 center, float strength) {
        Vec3 delta = center.subtract(mobPos);
        double distance = delta.length();
        Vec3 velocity = mob.getDeltaMovement();

        if (distance <= SingularityStats.HORIZON_RADIUS) {
            // Near the core the mob is held in place instead of being pulled through it.
            mob.setDeltaMovement(velocity.scale(0.5));
            return;
        }

        double falloff = 0.35 + 0.65 * (1.0 - Math.min(1.0, distance / SingularityStats.RADIUS));
        double speed = SingularityStats.MOB_MAX_SPEED * falloff * strength;
        Vec3 desired = delta.scale(speed / distance);
        mob.setDeltaMovement(velocity.scale(0.6).add(desired.scale(0.4)));
        mob.hasImpulse = true;
    }

    private static void pullToward(Entity entity, Vec3 target, float strength) {
        Vec3 delta = target.subtract(entity.position());
        double distance = delta.length();
        if (distance < 0.8) {
            return; // close enough: vanilla pickup takes over
        }
        double speed = Math.min(SingularityStats.ITEM_MAX_SPEED, 0.12 + distance * 0.08) * strength;
        Vec3 desired = delta.scale(speed / distance);
        entity.setDeltaMovement(entity.getDeltaMovement().scale(0.5).add(desired.scale(0.5)));
        entity.hasImpulse = true;
    }

    private static <T extends Entity> List<T> nearest(List<T> list, Vec3 center, int max) {
        if (list.size() <= max) {
            return list;
        }
        List<T> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingDouble((T e) -> SingularityTargeting.centerOf(e).subtract(center).lengthSqr()));
        return new ArrayList<>(sorted.subList(0, max));
    }
}