package com.ndefix.artheon.seal;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Finds the target point, adapts the circle's height to the free space above it and creates the seal there.
 * Never loads chunks.
 * Target point: the block the player looks at (up to 16 blocks); looking at the sky, at nothing or at a ceiling
 * puts the seal above the player instead. The point is then lowered onto the ground, and the circle is placed
 * up to 8 blocks above it, or just under the ceiling (tunnels, caves, tree canopies) when there is less room.
 */
public final class BladeSealSpawner {

    public enum Result {
        SPAWNED(null),
        NOT_LOADED("not_loaded"),
        NO_SPACE("no_space"),
        ALREADY_ACTIVE("already_active"),
        TOO_MANY("too_many");

        private final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean isSuccess() {
            return this == SPAWNED;
        }

        public String translationKey() {
            return "message." + Constants.MOD_ID + ".seal_of_a_hundred_blades.fail." + key;
        }
    }

    private BladeSealSpawner() {
    }

    public static Result trySpawn(ServerLevel level, ServerPlayer player) {
        int total = 0;
        for (BladeSealEntity existing : level.getEntities(ModEntities.BLADE_SEAL, e -> !e.isRemoved())) {
            total++;
            if (player.getUUID().equals(existing.getOwnerId())) {
                return Result.ALREADY_ACTIVE;
            }
        }
        if (total >= BladeSealStats.MAX_PER_WORLD) {
            return Result.TOO_MANY;
        }

        Vec3 eye = player.getEyePosition();
        if (!level.hasChunkAt(BlockPos.containing(eye))) {
            return Result.NOT_LOADED;
        }
        Vec3 base = findBasePoint(level, player, eye);
        if (base == null || !level.hasChunkAt(BlockPos.containing(base))) {
            return Result.NOT_LOADED;
        }

        int x = Mth.floor(base.x);
        int z = Mth.floor(base.z);
        int groundY = findGroundCell(level, x, Mth.floor(base.y), z);
        int clearance = measureClearance(level, x, groundY, z);
        if (clearance < BladeSealStats.MIN_CLEARANCE) {
            return Result.NO_SPACE;
        }
        // Free cells are groundY+1 .. groundY+clearance; the 1x1 box of the entity sits in the top one,
        // so under a ceiling the circle hangs right below it, and in the open it is HEIGHT_ABOVE_GROUND higher.
        double centerY = groundY + clearance + 0.5;
        return spawnAt(level, player, base.x, centerY, base.z);
    }

    /** Null only when the end of the look ray is in an unloaded chunk. */
    private static Vec3 findBasePoint(ServerLevel level, ServerPlayer player, Vec3 eye) {
        Vec3 end = eye.add(player.getLookAngle().scale(BladeSealStats.TARGET_RANGE));
        if (!level.hasChunkAt(BlockPos.containing(end))) {
            return null;
        }
        BlockHitResult hit = level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() == HitResult.Type.MISS || hit.getDirection() == Direction.DOWN) {
            return player.position();
        }
        Direction face = hit.getDirection();
        // Nudge the point out of the block that was hit.
        return hit.getLocation().add(face.getStepX() * 0.1, face.getStepY() * 0.1, face.getStepZ() * 0.1);
    }

    /**
     * Lowers the start cell until the block below it has a collision shape (floor), at most GROUND_SEARCH_DEPTH cells.
     * Handles aiming at a wall at eye height or jumping. If no ground is found, the start cell is kept.
     * Reads one loaded column only.
     */
    private static int findGroundCell(ServerLevel level, int x, int startY, int z) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int dy = 0; dy <= BladeSealStats.GROUND_SEARCH_DEPTH; dy++) {
            int y = startY - dy;
            cursor.set(x, y - 1, z);
            if (level.isOutsideBuildHeight(cursor)) {
                break;
            }
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                return y;
            }
        }
        return startY;
    }

    /** Number of consecutive free blocks above the ground cell, at most HEIGHT_ABOVE_GROUND. Reads one loaded column only. */
    private static int measureClearance(ServerLevel level, int x, int groundY, int z) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int clearance = 0;
        for (int dy = 1; dy <= BladeSealStats.HEIGHT_ABOVE_GROUND; dy++) {
            cursor.set(x, groundY + dy, z);
            if (level.isOutsideBuildHeight(cursor)) {
                break;
            }
            if (!level.getBlockState(cursor).getCollisionShape(level, cursor).isEmpty()) {
                break;
            }
            clearance = dy;
        }
        return clearance;
    }

    private static Result spawnAt(ServerLevel level, ServerPlayer player, double x, double centerY, double z) {
        BladeSealEntity entity = ModEntities.BLADE_SEAL.create(level);
        if (entity == null) {
            return Result.NO_SPACE;
        }
        entity.setOwnerId(player.getUUID());
        // The entity origin is its feet; the 1.0 high box is centered on the chosen point.
        entity.moveTo(x, centerY - 0.5, z, 0.0F, 0.0F);
        level.addFreshEntity(entity);

        level.playSound(null, x, centerY, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.8F);
        level.playSound(null, x, centerY, z, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.9F);
        return Result.SPAWNED;
    }
}