package com.ndefix.artheon.storm;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.registry.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;

/**
 * Finds the aimed hostile mob and starts the chain by launching the first arc above it. Never loads chunks.
 * The lightning is not a vanilla bolt: it needs no sky, sets nothing on fire and does not charge creepers.
 */
public final class StormcallerSpawner {

    public enum Result {
        SPAWNED(null),
        NOT_LOADED("not_loaded"),
        NO_TARGET("no_target");

        private final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean isSuccess() {
            return this == SPAWNED;
        }

        public String translationKey() {
            return "message." + Constants.MOD_ID + ".stormcallers_sigil.fail." + key;
        }
    }

    private StormcallerSpawner() {
    }

    public static Result trySpawn(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(StormcallerStats.TARGET_RANGE));
        if (!level.hasChunkAt(BlockPos.containing(eye)) || !level.hasChunkAt(BlockPos.containing(end))) {
            return Result.NOT_LOADED;
        }

        Mob target = StormcallerTargeting.findAimedMob(level, player, eye, end);
        if (target == null) {
            return Result.NO_TARGET;
        }
        StormArcEntity arc = ModEntities.STORM_ARC.create(level);
        if (arc == null) {
            return Result.NO_TARGET;
        }

        Vec3 impact = SingularityTargeting.centerOf(target);
        Vec3 start = impact.add(0.0, boltHeight(level, target, impact), 0.0);
        arc.launch(player.getUUID(), target.getUUID(), start, impact, 0, new HashSet<>());
        level.addFreshEntity(arc);
        if (Ascension.isEquippedAscended(player, ModItems.STORMCALLERS_SIGIL)) {
            double height = boltHeight(level, target, impact);
            AscensionEffectEntity.spawn(level, AscensionEffectType.TEMPEST, impact.add(0.0, height, 0.0),
                    new Vec3(0.0, target.getY() - impact.y - height, 0.0), 6.0F, 130, player);
        }

        // Cast feedback at the player; the bolt itself makes its own sounds and particles.
        Vec3 chest = player.position().add(0.0, player.getBbHeight() * 0.6, 0.0);
        level.playSound(null, chest.x, chest.y, chest.z, SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.PLAYERS, 0.7F, 1.9F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, chest.x, chest.y, chest.z, 12, 0.3, 0.4, 0.3, 0.3);
        return Result.SPAWNED;
    }

    /** Height of the bolt's start above the target: SKY_HEIGHT, or just under a ceiling when there is one (indoors). */
    private static double boltHeight(ServerLevel level, Mob target, Vec3 impact) {
        Vec3 top = impact.add(0.0, StormcallerStats.SKY_HEIGHT, 0.0);
        // Same chunk column as the target, so it is loaded.
        BlockHitResult hit = level.clip(new ClipContext(impact, top, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, target));
        if (hit.getType() == HitResult.Type.MISS) {
            return StormcallerStats.SKY_HEIGHT;
        }
        return Math.max(StormcallerStats.MIN_SKY_HEIGHT, hit.getLocation().y - impact.y - 0.1);
    }
}
