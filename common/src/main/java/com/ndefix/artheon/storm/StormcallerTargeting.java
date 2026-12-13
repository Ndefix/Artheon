package com.ndefix.artheon.storm;

import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.tag.ModTags;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Who the sigil may strike. Server side only. Players are never Mobs. Never loads chunks. */
public final class StormcallerTargeting {

    private StormcallerTargeting() {
    }

    /** Hostile (MONSTER category) mob that is not listed in the artheon:stormcaller_immune tag. */
    public static boolean isHostile(Mob mob) {
        return mob.isAlive()
                && mob.getType().getCategory() == MobCategory.MONSTER
                && !mob.getType().is(ModTags.STORMCALLER_IMMUNE);
    }

    /**
     * The nearest hostile mob on the look ray. The ray stops at the first solid block, and every hit box is
     * inflated a little (aim assist). Both ends of the ray must already be in loaded chunks (checked by the caller).
     */
    public static Mob findAimedMob(ServerLevel level, ServerPlayer player, Vec3 eye, Vec3 end) {
        BlockHitResult blockHit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        Vec3 reach = blockHit.getType() == HitResult.Type.MISS ? end : blockHit.getLocation();

        double margin = StormcallerStats.AIM_ASSIST;
        AABB search = new AABB(eye, reach).inflate(margin + 1.0);

        Mob best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Mob mob : level.getEntitiesOfClass(Mob.class, search, StormcallerTargeting::isHostile)) {
            Optional<Vec3> hit = mob.getBoundingBox().inflate(margin).clip(eye, reach);
            if (hit.isEmpty()) {
                continue;
            }
            double distance = eye.distanceToSqr(hit.get());
            if (distance < bestDistance) {
                bestDistance = distance;
                best = mob;
            }
        }
        return best;
    }

    /** The nearest not yet hit hostile mob around the point that the bolt can reach in a straight line. */
    public static Mob findNext(ServerLevel level, Entity source, Vec3 from, Set<UUID> alreadyHit) {
        double radius = StormcallerStats.CHAIN_RADIUS;
        if (!SingularityTargeting.isAreaLoaded(level, from, radius)) {
            return null;
        }

        double radiusSqr = radius * radius;
        AABB box = AABB.ofSize(from, radius * 2.0, radius * 2.0, radius * 2.0);
        List<Mob> candidates = new ArrayList<>(level.getEntitiesOfClass(Mob.class, box,
                mob -> isHostile(mob)
                        && !alreadyHit.contains(mob.getUUID())
                        && SingularityTargeting.centerOf(mob).subtract(from).lengthSqr() <= radiusSqr));
        if (candidates.isEmpty()) {
            return null;
        }
        candidates.sort(Comparator.comparingDouble(
                (Mob mob) -> SingularityTargeting.centerOf(mob).subtract(from).lengthSqr()));

        int tested = 0;
        for (Mob mob : candidates) {
            if (tested++ >= StormcallerStats.MAX_LOS_TESTS) {
                break;
            }
            if (SingularityTargeting.hasLineOfSight(level, source, from, SingularityTargeting.centerOf(mob))) {
                return mob;
            }
        }
        return null;
    }
}
