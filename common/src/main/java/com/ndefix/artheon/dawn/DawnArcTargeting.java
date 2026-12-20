package com.ndefix.artheon.dawn;

import com.ndefix.artheon.tag.ModTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;

/** Who the arrow may hit. Server side only. Players are never Mobs. */
public final class DawnArcTargeting {

    private DawnArcTargeting() {
    }

    /** Hostile (MONSTER category) mob that is not listed in the artheon:dawn_arc_immune tag. */
    public static boolean isHostile(Mob mob) {
        return mob.isAlive()
                && mob.getType().getCategory() == MobCategory.MONSTER
                && !mob.getType().is(ModTags.DAWN_ARC_IMMUNE);
    }
}