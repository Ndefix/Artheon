package com.ndefix.artheon.dawn;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Creates and finds the bow of a player. Never loads chunks. */
public final class DawnBowSpawner {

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
            return "message." + Constants.MOD_ID + ".arc_of_the_dawn.fail." + key;
        }
    }

    private DawnBowSpawner() {
    }

    public static Result trySpawn(ServerLevel level, ServerPlayer player) {
        int total = 0;
        for (DawnBowEntity existing : level.getEntities(ModEntities.DAWN_BOW, e -> !e.isRemoved())) {
            total++;
            // A bow that is already fading after a shot does not block drawing the next one.
            if (existing.isDrawing() && player.getUUID().equals(existing.getOwnerId())) {
                return Result.ALREADY_ACTIVE;
            }
        }
        if (total >= DawnArcStats.MAX_PER_WORLD) {
            return Result.TOO_MANY;
        }
        if (!level.hasChunkAt(player.blockPosition())) {
            return Result.NOT_LOADED;
        }

        DawnBowEntity bow = ModEntities.DAWN_BOW.create(level);
        if (bow == null) {
            return Result.NOT_LOADED;
        }
        bow.setOwnerId(player.getUUID());
        bow.moveTo(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F);
        level.addFreshEntity(bow);

        Vec3 pos = DawnArcGeometry.frame(player, 1.0F).center();
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.6F);
        level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.5F, 1.8F);
        return Result.SPAWNED;
    }

    /** The bow this player is currently drawing, or null. */
    public static DawnBowEntity findDrawing(ServerLevel level, ServerPlayer player) {
        for (DawnBowEntity existing : level.getEntities(ModEntities.DAWN_BOW, e -> !e.isRemoved())) {
            if (existing.isDrawing() && player.getUUID().equals(existing.getOwnerId())) {
                return existing;
            }
        }
        return null;
    }
}