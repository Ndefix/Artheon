package com.ndefix.artheon.eye;

import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.tag.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Who the eye may burn. Server side only. Players are never Mobs. Never loads chunks. */
public final class AbyssEyeTargeting {

    private AbyssEyeTargeting() {
    }

    /** Hostile (MONSTER category) mob that is not listed in the artheon:abyss_eye_immune tag. */
    public static boolean isHostile(Mob mob) {
        return mob.isAlive()
                && mob.getType().getCategory() == MobCategory.MONSTER
                && !mob.getType().is(ModTags.ABYSS_EYE_IMMUNE);
    }

    /** Up to max visible hostile mobs around the center, nearest first. */
    public static List<Mob> visibleTargets(ServerLevel level, Entity source, Vec3 center, int max) {
        double range = AbyssEyeStats.RANGE;
        if (!SingularityTargeting.isAreaLoaded(level, center, range)) {
            return List.of();
        }
        double rangeSqr = range * range;
        AABB box = AABB.ofSize(center, range * 2.0, range * 2.0, range * 2.0);
        List<Mob> candidates = new ArrayList<>(level.getEntitiesOfClass(Mob.class, box,
                mob -> isHostile(mob) && SingularityTargeting.centerOf(mob).distanceToSqr(center) <= rangeSqr));
        candidates.sort(Comparator.comparingDouble(
                (Mob mob) -> SingularityTargeting.centerOf(mob).distanceToSqr(center)));

        List<Mob> result = new ArrayList<>();
        int tests = max + AbyssEyeStats.EXTRA_LOS_TESTS;
        for (Mob mob : candidates) {
            if (result.size() >= max || tests-- <= 0) {
                break;
            }
            if (canSee(level, source, center, SingularityTargeting.centerOf(mob))) {
                result.add(mob);
            }
        }
        return result;
    }

    /** Uses collision shapes, so grass and flowers do not block the gaze. */
    public static boolean canSee(ServerLevel level, Entity source, Vec3 from, Vec3 to) {
        if (!level.hasChunkAt(BlockPos.containing(from)) || !level.hasChunkAt(BlockPos.containing(to))) {
            return false;
        }
        return level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, source))
                .getType() == HitResult.Type.MISS;
    }
}
