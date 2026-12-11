package com.ndefix.artheon.singularity;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Finds a safe spot in front of the player and creates the singularity there. Never loads chunks. */
public final class SingularitySpawner {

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
            return "message." + Constants.MOD_ID + ".heart_of_singularity.fail." + key;
        }
    }

    private SingularitySpawner() {
    }

    public static Result trySpawn(ServerLevel level, ServerPlayer player) {
        int total = 0;
        for (SingularityEntity existing : level.getEntities(ModEntities.SINGULARITY, e -> !e.isRemoved())) {
            total++;
            if (player.getUUID().equals(existing.getOwnerId())) {
                return Result.ALREADY_ACTIVE;
            }
        }
        if (total >= SingularityStats.MAX_PER_WORLD) {
            return Result.TOO_MANY;
        }

        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        if (!level.hasChunkAt(BlockPos.containing(eye))) {
            return Result.NOT_LOADED;
        }

        // Walk back from the preferred distance until the spot is free and in line of sight.
        for (double distance = SingularityStats.SPAWN_DISTANCE;
             distance >= SingularityStats.MIN_SPAWN_DISTANCE - 1.0E-6; distance -= 0.5) {
            Vec3 center = eye.add(look.scale(distance));
            BlockPos pos = BlockPos.containing(center);
            if (level.isOutsideBuildHeight(pos) || !level.hasChunkAt(pos)) {
                continue;
            }
            if (!SingularityTargeting.hasLineOfSight(level, player, eye, center)) {
                continue;
            }
            if (!level.noCollision(player, AABB.ofSize(center, 1.0, 1.0, 1.0))) {
                continue;
            }
            return spawnAt(level, player, center);
        }
        return Result.NO_SPACE;
    }

    private static Result spawnAt(ServerLevel level, ServerPlayer player, Vec3 center) {
        SingularityEntity entity = ModEntities.SINGULARITY.create(level);
        if (entity == null) {
            return Result.NO_SPACE;
        }
        entity.setOwnerId(player.getUUID());
        // The entity origin is its feet; the 1.0 high box is centered on the chosen point.
        entity.moveTo(center.x, center.y - 0.5, center.z, 0.0F, 0.0F);
        level.addFreshEntity(entity);

        level.playSound(null, center.x, center.y, center.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1.0F, 1.1F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 0.7F);
        return Result.SPAWNED;
    }
}