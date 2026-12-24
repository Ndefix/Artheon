package com.ndefix.artheon.vein;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.network.VeinPulsePayload;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import com.ndefix.artheon.registry.ModItems;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Server side of one pulse: scans around the player and sends the result to that player only.
 * The ore list is never sent to other players. Never loads chunks.
 * The packet is the vanilla ClientboundCustomPayloadPacket, so the same code works on Fabric and NeoForge;
 * only the payload type registration is loader specific.
 */
public final class VeinPulse {

    public enum Result {
        SENT(null),
        NOT_LOADED("not_loaded");

        private final String key;

        Result(String key) {
            this.key = key;
        }

        public boolean isSuccess() {
            return this == SENT;
        }

        public String translationKey() {
            return "message." + Constants.MOD_ID + ".veinseekers_eye.fail." + key;
        }
    }

    /** found = number of highlighted ores (after the MAX_ORES limit). */
    public record Outcome(Result result, int found) {
    }

    /** Ascended: night vision, haste, hostile mobs glow and a halo floats over the player. */
    private static void allSeeing(ServerLevel level, ServerPlayer player, Vec3 center, int radius, int duration) {
        // Night vision flickers during its last 10 seconds, so it lasts longer than the highlight.
        player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, duration + 200, 0, true, false, true));
        player.addEffect(new MobEffectInstance(MobEffects.DIG_SPEED, duration, 1, true, false, true));
        AABB box = AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box,
                mob -> mob.getType().getCategory() == MobCategory.MONSTER)) {
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, duration, 0), player);
        }
        AscensionEffectEntity.spawn(level, AscensionEffectType.ALL_SEEING, player.position(), Vec3.ZERO,
                2.0F, duration, player);
    }

    private VeinPulse() {
    }

    public static Outcome cast(ServerLevel level, ServerPlayer player) {
        Vec3 center = player.position().add(0.0, player.getBbHeight() * 0.5, 0.0);
        ItemStack eye = UpgradeEffects.equipped(player, ModItems.VEINSEEKERS_EYE);
        int radius = VeinStats.RADIUS + (int) UpgradeEffects.total(eye, UpgradeStat.RADIUS);
        int duration = VeinStats.HIGHLIGHT_TICKS + 20 * (int) UpgradeEffects.total(eye, UpgradeStat.DURATION);
        boolean ascended = Ascension.isAscended(eye);
        if (!VeinScanner.isAreaLoaded(level, center, radius)) {
            return new Outcome(Result.NOT_LOADED, 0);
        }

        List<BlockPos> ores = VeinScanner.scan(level, center, radius);
        if (ascended) {
            allSeeing(level, player, center, radius, duration);
        }
        player.connection.send(new ClientboundCustomPayloadPacket(
                new VeinPulsePayload(center.x, center.y, center.z,
                        new VeinPulsePayload.Style(radius, duration, ascended), ores)));

        level.playSound(null, center.x, center.y, center.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 1.8F);
        level.playSound(null, center.x, center.y, center.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 0.9F);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 16, 0.4, 0.4, 0.4, 0.15);
        return new Outcome(Result.SENT, ores.size());
    }
}
