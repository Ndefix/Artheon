package com.ndefix.artheon.teleport;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.tag.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Server-side safety validation for a standing player at a given position.
 * The order of checks matters: no block is read before every chunk touched by the
 * player's bounding box is confirmed loaded, so this never forces chunk loading.
 */
public final class AnchorSafety {

    private static final double EPSILON = 1.0E-5;
    /** How many blocks below the feet block are scanned for ground. */
    private static final int MAX_SUPPORT_SCAN = 3;

    public enum Result {
        SAFE(null),
        INVALID("invalid"),
        OUT_OF_BOUNDS("out_of_bounds"),
        NOT_LOADED("not_loaded"),
        BLOCKED("blocked"),
        DANGEROUS("dangerous"),
        NO_GROUND("no_ground");

        private final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean isSafe() {
            return this == SAFE;
        }

        public String translationKey() {
            return "message." + Constants.MOD_ID + ".wayfarers_anchor.fail." + key;
        }
    }

    private AnchorSafety() {
    }

    public static Result check(ServerLevel level, Player player, Vec3 position) {
        if (!Double.isFinite(position.x) || !Double.isFinite(position.y) || !Double.isFinite(position.z)) {
            return Result.INVALID;
        }

        AABB box = EntityType.PLAYER.getDimensions().makeBoundingBox(position.x, position.y, position.z);
        int minX = Mth.floor(box.minX);
        int minY = Mth.floor(box.minY);
        int minZ = Mth.floor(box.minZ);
        int maxX = Mth.floor(box.maxX - EPSILON);
        int maxY = Mth.floor(box.maxY - EPSILON);
        int maxZ = Mth.floor(box.maxZ - EPSILON);

        // 1. World limits (no block access).
        if (level.isOutsideBuildHeight(minY) || level.isOutsideBuildHeight(maxY)) {
            return Result.OUT_OF_BOUNDS;
        }
        if (!level.getWorldBorder().isWithinBounds(box)) {
            return Result.OUT_OF_BOUNDS;
        }

        // 2. Every chunk under the bounding box must already be loaded (non-loading lookup).
        for (int chunkX = SectionPos.blockToSectionCoord(minX); chunkX <= SectionPos.blockToSectionCoord(maxX); chunkX++) {
            for (int chunkZ = SectionPos.blockToSectionCoord(minZ); chunkZ <= SectionPos.blockToSectionCoord(maxZ); chunkZ++) {
                if (!level.hasChunk(chunkX, chunkZ)) {
                    return Result.NOT_LOADED;
                }
            }
        }

        // 3. The player must physically fit.
        if (!level.noCollision(player, box)) {
            return Result.BLOCKED;
        }

        // 4. Hazards inside the bounding box.
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
                for (int z = minZ; z <= maxZ; z++) {
                    if (isHazard(level.getBlockState(cursor.set(x, y, z)))) {
                        return Result.DANGEROUS;
                    }
                }
            }
        }

        // 5. Ground (or water) within a short distance below, and no hazard on the way down.
        boolean supported = false;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                for (int dy = 0; dy <= MAX_SUPPORT_SCAN; dy++) {
                    cursor.set(x, minY - dy, z);
                    BlockState state = level.getBlockState(cursor);
                    if (isHazard(state)) {
                        return Result.DANGEROUS;
                    }
                    if (!state.getCollisionShape(level, cursor).isEmpty() || !state.getFluidState().isEmpty()) {
                        supported = true;
                        break;
                    }
                }
            }
        }
        return supported ? Result.SAFE : Result.NO_GROUND;
    }

    private static boolean isHazard(BlockState state) {
        return state.is(ModTags.UNSAFE_TELEPORT_BLOCKS) || state.getFluidState().is(FluidTags.LAVA);
    }
}