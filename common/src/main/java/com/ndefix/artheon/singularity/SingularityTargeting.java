package com.ndefix.artheon.singularity;

import com.ndefix.artheon.mixin.ItemEntityAccessor;
import com.ndefix.artheon.tag.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/** Who and what the singularity may affect. Server side only. */
public final class SingularityTargeting {

    /** Mirrors ItemEntity.INFINITE_PICKUP_DELAY (private in vanilla): decorative, never collectable items. */
    private static final int INFINITE_PICKUP_DELAY = 32767;

    private SingularityTargeting() {
    }

    public static Vec3 centerOf(Entity entity) {
        return new Vec3(entity.getX(), entity.getY(0.5), entity.getZ());
    }

    /** Hostile (MONSTER category) mobs that are not listed in the artheon:singularity_immune tag. Players are never Mobs. */
    public static boolean isValidMob(Mob mob, Vec3 center, double radius) {
        if (!mob.isAlive() || mob.isPassenger()) {
            return false;
        }
        if (mob.getType().getCategory() != MobCategory.MONSTER) {
            return false;
        }
        if (mob.getType().is(ModTags.SINGULARITY_IMMUNE)) {
            return false;
        }
        return centerOf(mob).subtract(center).lengthSqr() <= radius * radius;
    }

    /** Skips items reserved for, or thrown by, another player and never-collectable decorative items. */
    public static boolean isPullableItem(ItemEntity item, UUID ownerId) {
        if (!item.isAlive() || item.getItem().isEmpty()) {
            return false;
        }
        ItemEntityAccessor accessor = (ItemEntityAccessor) item;
        UUID target = accessor.artheon$getTarget();
        if (target != null && !target.equals(ownerId)) {
            return false;
        }
        UUID thrower = accessor.artheon$getThrower();
        if (thrower != null && !thrower.equals(ownerId)) {
            return false;
        }
        return accessor.artheon$getPickupDelay() != INFINITE_PICKUP_DELAY;
    }

    /** Orbs have no owner in vanilla; skip an orb if another player is closer to it than the owner. */
    public static boolean isPullableOrb(ExperienceOrb orb, ServerPlayer owner, ServerLevel level) {
        if (!orb.isAlive()) {
            return false;
        }
        double ownerDistance = orb.distanceToSqr(owner);
        for (ServerPlayer other : level.players()) {
            if (other == owner || other.isSpectator() || !other.isAlive()) {
                continue;
            }
            if (orb.distanceToSqr(other) < ownerDistance) {
                return false;
            }
        }
        return true;
    }

    /** Never ray-casts into chunks that are not loaded, so it cannot force chunk loading. */
    public static boolean hasLineOfSight(ServerLevel level, Entity source, Vec3 from, Vec3 to) {
        if (!level.hasChunkAt(BlockPos.containing(from)) || !level.hasChunkAt(BlockPos.containing(to))) {
            return false;
        }
        return level.clip(new ClipContext(from, to, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, source))
                .getType() == HitResult.Type.MISS;
    }

    /** True when the four corners of the square around the center are in loaded chunks. */
    public static boolean isAreaLoaded(ServerLevel level, Vec3 center, double radius) {
        return level.hasChunkAt(BlockPos.containing(center.x - radius, center.y, center.z - radius))
                && level.hasChunkAt(BlockPos.containing(center.x + radius, center.y, center.z - radius))
                && level.hasChunkAt(BlockPos.containing(center.x - radius, center.y, center.z + radius))
                && level.hasChunkAt(BlockPos.containing(center.x + radius, center.y, center.z + radius));
    }
}