package com.ndefix.artheon.eye;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

/** Opens the eye above a player. Never loads chunks. */
public final class AbyssEyeSpawner {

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
            return "message." + Constants.MOD_ID + ".eye_of_the_abyss.fail." + key;
        }
    }

    private AbyssEyeSpawner() {
    }

    public static Result trySpawn(ServerLevel level, ServerPlayer player, int activeTicks, boolean ascended) {
        int total = 0;
        for (AbyssEyeEntity existing : level.getEntities(ModEntities.ABYSS_EYE, e -> !e.isRemoved())) {
            total++;
            if (player.getUUID().equals(existing.getOwnerId())) {
                return Result.ALREADY_ACTIVE;
            }
        }
        if (total >= AbyssEyeStats.MAX_PER_WORLD) {
            return Result.TOO_MANY;
        }
        if (!level.hasChunkAt(player.blockPosition())) {
            return Result.NOT_LOADED;
        }

        AbyssEyeEntity eye = ModEntities.ABYSS_EYE.create(level);
        if (eye == null) {
            return Result.NOT_LOADED;
        }
        eye.setup(player.getUUID(), activeTicks, ascended);
        eye.moveTo(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F);
        level.addFreshEntity(eye);

        level.playSound(null, player.getX(), player.getY() + 3.0, player.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.5F);
        level.playSound(null, player.getX(), player.getY() + 3.0, player.getZ(),
                SoundEvents.PORTAL_AMBIENT, SoundSource.PLAYERS, 0.6F, 1.4F);
        return Result.SPAWNED;
    }
}
