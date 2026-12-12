package com.ndefix.artheon.aegis;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Creates the dome around the player, standing on the ground below them. Never loads chunks. */
public final class AegisSpawner {

    public enum Result {
        SPAWNED(null),
        NOT_LOADED("not_loaded"),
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
            return "message." + Constants.MOD_ID + ".aegis_of_the_unbroken.fail." + key;
        }
    }

    private AegisSpawner() {
    }

    public static Result trySpawn(ServerLevel level, ServerPlayer player) {
        int total = 0;
        for (AegisDomeEntity existing : level.getEntities(ModEntities.AEGIS_DOME, e -> !e.isRemoved())) {
            total++;
            if (player.getUUID().equals(existing.getOwnerId())) {
                return Result.ALREADY_ACTIVE;
            }
        }
        if (total >= AegisStats.MAX_PER_WORLD) {
            return Result.TOO_MANY;
        }

        Vec3 position = player.position();
        if (!level.hasChunkAt(BlockPos.containing(position))) {
            return Result.NOT_LOADED;
        }
        return spawnAt(level, player, position.x, findGroundY(level, position), position.z);
    }

    /**
     * Top of the first block with a collision shape under the player's feet (at most GROUND_SEARCH_DEPTH cells down),
     * so a jump does not lift the dome into the air. If there is no ground in reach, the player's height is used.
     * Reads one loaded column only.
     */
    private static double findGroundY(ServerLevel level, Vec3 position) {
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
        int x = Mth.floor(position.x);
        int z = Mth.floor(position.z);
        int startY = Mth.floor(position.y - 1.0E-3);
        for (int dy = 0; dy <= AegisStats.GROUND_SEARCH_DEPTH; dy++) {
            cursor.set(x, startY - dy, z);
            if (level.isOutsideBuildHeight(cursor)) {
                break;
            }
            VoxelShape shape = level.getBlockState(cursor).getCollisionShape(level, cursor);
            if (!shape.isEmpty()) {
                return cursor.getY() + shape.max(Direction.Axis.Y);
            }
        }
        return position.y;
    }

    private static Result spawnAt(ServerLevel level, ServerPlayer player, double x, double baseY, double z) {
        AegisDomeEntity entity = ModEntities.AEGIS_DOME.create(level);
        if (entity == null) {
            return Result.NOT_LOADED;
        }
        entity.setOwnerId(player.getUUID());
        entity.moveTo(x, baseY, z, 0.0F, 0.0F);
        level.addFreshEntity(entity);

        level.playSound(null, x, baseY, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.9F, 1.6F);
        level.playSound(null, x, baseY, z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
        return Result.SPAWNED;
    }
}