package com.ndefix.artheon.seal;

import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.singularity.SingularityTargeting;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Server-side target selection of one seal. The mob list is rescanned every few ticks and reused in between,
 * all queries use the loaded-entity lookup and the line-of-sight helper, so nothing here loads chunks.
 */
public final class BladeSealStrikes {

    private final BladeSealEntity source;
    /** Entity id -> seal age at which that mob may be targeted again. */
    private final Map<Integer, Integer> nextStrikeTick = new HashMap<>();

    private List<Mob> mobs = List.of();
    private boolean areaLoaded;
    private boolean needsScan = true;
    private int launched;

    public BladeSealStrikes(BladeSealEntity source) {
        this.source = source;
    }

    public void tick(ServerLevel level, ServerPlayer owner, int age) {
        if (launched >= BladeSealStats.MAX_BLADES || age % BladeSealStats.LAUNCH_INTERVAL != 0) {
            return;
        }

        Vec3 center = SingularityTargeting.centerOf(source);
        if (needsScan || age % BladeSealStats.SCAN_INTERVAL == 0) {
            scan(level, center);
            needsScan = false;
        }
        if (!areaLoaded) {
            return;
        }

        Mob target = pickTarget(age);
        if (target == null) {
            return;
        }
        // Set before the attempt, so a mob whose path is blocked is not re-tested (ray cast) every tick.
        nextStrikeTick.put(target.getId(), age + BladeSealStats.MOB_HIT_INTERVAL);
        if (launch(level, owner, center, target)) {
            launched++;
        }
    }

    private void scan(ServerLevel level, Vec3 center) {
        double radius = BladeSealStats.RADIUS;
        areaLoaded = SingularityTargeting.isAreaLoaded(level, center, radius);
        if (!areaLoaded) {
            mobs = List.of();
            return;
        }
        AABB box = new AABB(center.x - radius, center.y - BladeSealStats.MAX_FALL_DISTANCE, center.z - radius,
                center.x + radius, center.y, center.z + radius);
        mobs = nearest(level.getEntitiesOfClass(Mob.class, box, mob -> BladeSealTargeting.isInsideSeal(mob, center)),
                center, BladeSealStats.MAX_MOBS);
    }

    /** Random choice among the mobs whose hit interval has elapsed; no allocation. */
    private Mob pickTarget(int age) {
        int ready = 0;
        for (Mob mob : mobs) {
            if (isReady(mob, age)) {
                ready++;
            }
        }
        if (ready == 0) {
            return null;
        }
        int pick = source.getRandom().nextInt(ready);
        for (Mob mob : mobs) {
            if (isReady(mob, age) && pick-- == 0) {
                return mob;
            }
        }
        return null;
    }

    private boolean isReady(Mob mob, int age) {
        return mob.isAlive() && age >= nextStrikeTick.getOrDefault(mob.getId(), 0);
    }

    private boolean launch(ServerLevel level, ServerPlayer owner, Vec3 center, Mob target) {
        Vec3 pos = SingularityTargeting.centerOf(target);
        double startY = center.y - BladeSealStats.BLADE_START_OFFSET;
        double distance = startY - pos.y;
        if (distance < 0.5) {
            return false;
        }

        int fallTicks = Math.max(BladeSealStats.MIN_FALL_TICKS, (int) Math.ceil(distance / BladeSealStats.FALL_SPEED));
        Vec3 motion = target.getDeltaMovement();
        double leadX = Mth.clamp(motion.x * fallTicks, -BladeSealStats.MAX_LEAD, BladeSealStats.MAX_LEAD);
        double leadZ = Mth.clamp(motion.z * fallTicks, -BladeSealStats.MAX_LEAD, BladeSealStats.MAX_LEAD);

        // Prefer the predicted spot; if the blade's path to it is blocked, aim at the mob's current spot.
        if (spawnBlade(level, owner, startY, pos.x + leadX, pos.z + leadZ, pos.y, fallTicks)) {
            return true;
        }
        return (leadX != 0.0 || leadZ != 0.0) && spawnBlade(level, owner, startY, pos.x, pos.z, pos.y, fallTicks);
    }

    private boolean spawnBlade(ServerLevel level, ServerPlayer owner, double startY, double x, double z,
                               double impactY, int fallTicks) {
        // The blade falls vertically, so the whole column from the circle down to the target must be clear.
        if (!SingularityTargeting.hasLineOfSight(level, source, new Vec3(x, startY, z), new Vec3(x, impactY, z))) {
            return false;
        }
        FallingBladeEntity blade = ModEntities.FALLING_BLADE.create(level);
        if (blade == null) {
            return false;
        }
        blade.moveTo(x, startY, z, 0.0F, 0.0F);
        blade.launch(owner.getUUID(), impactY, fallTicks);
        level.addFreshEntity(blade);
        return true;
    }

    private static List<Mob> nearest(List<Mob> list, Vec3 center, int max) {
        if (list.size() <= max) {
            return list;
        }
        List<Mob> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingDouble((Mob m) -> SingularityTargeting.centerOf(m).subtract(center).lengthSqr()));
        return new ArrayList<>(sorted.subList(0, max));
    }
}