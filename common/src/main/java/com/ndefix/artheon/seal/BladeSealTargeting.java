package com.ndefix.artheon.seal;

import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.tag.ModTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.phys.Vec3;

/** Who the seal may strike. Server side only. Players are never Mobs. */
public final class BladeSealTargeting {

    private BladeSealTargeting() {
    }

    /** Hostile (MONSTER category) mob that is not listed in the artheon:blade_seal_immune tag. */
    public static boolean isHostile(Mob mob) {
        return mob.isAlive()
                && mob.getType().getCategory() == MobCategory.MONSTER
                && !mob.getType().is(ModTags.BLADE_SEAL_IMMUNE);
    }

    /** Hostile mob inside the circle (horizontally) and far enough below it. */
    public static boolean isInsideSeal(Mob mob, Vec3 center) {
        if (!isHostile(mob)) {
            return false;
        }
        Vec3 pos = SingularityTargeting.centerOf(mob);
        double dx = pos.x - center.x;
        double dz = pos.z - center.z;
        if (dx * dx + dz * dz > BladeSealStats.RADIUS * BladeSealStats.RADIUS) {
            return false;
        }
        double drop = center.y - pos.y;
        return drop >= BladeSealStats.MIN_FALL_DISTANCE && drop <= BladeSealStats.MAX_FALL_DISTANCE;
    }
}