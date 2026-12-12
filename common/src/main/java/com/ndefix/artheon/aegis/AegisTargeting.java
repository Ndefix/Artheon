package com.ndefix.artheon.aegis;

import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.tag.ModTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** What the dome repels, destroys and protects. Server side only. Players are never Mobs. */
public final class AegisTargeting {

    private AegisTargeting() {
    }

    /** Hostile (MONSTER category) mob that is not listed in the artheon:aegis_immune tag. */
    public static boolean isHostile(Mob mob) {
        return mob.isAlive()
                && !mob.isPassenger()
                && mob.getType().getCategory() == MobCategory.MONSTER
                && !mob.getType().is(ModTags.AEGIS_IMMUNE);
    }

    /** The dome is a sphere around its base; everything more than BELOW_BASE_TOLERANCE under the base is outside. */
    public static boolean isInside(Entity entity, Vec3 base) {
        Vec3 offset = SingularityTargeting.centerOf(entity).subtract(base);
        return offset.y >= -AegisStats.BELOW_BASE_TOLERANCE
                && offset.lengthSqr() <= AegisStats.RADIUS * AegisStats.RADIUS;
    }

    /** Projectile fired by a hostile (MONSTER) mob. Projectiles of players and of unowned dispensers pass. */
    public static boolean isHostileProjectile(Projectile projectile) {
        return !projectile.isRemoved()
                && projectile.getOwner() instanceof Mob owner
                && owner.getType().getCategory() == MobCategory.MONSTER;
    }

    public static <T extends Entity> List<T> nearest(List<T> list, Vec3 base, int max) {
        if (list.size() <= max) {
            return list;
        }
        List<T> sorted = new ArrayList<>(list);
        sorted.sort(Comparator.comparingDouble((T e) -> SingularityTargeting.centerOf(e).subtract(base).lengthSqr()));
        return new ArrayList<>(sorted.subList(0, max));
    }
}