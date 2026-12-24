package com.ndefix.artheon.singularity;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.registry.ModItems;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * The singularity itself. The server runs all logic; the only synchronized value is the current phase,
 * which changes four times per lifetime. Clients animate and spawn particles from it locally.
 * Not saved to disk: after a chunk unload or restart it simply disappears (the item cooldown stays).
 */
public class SingularityEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(SingularityEntity.class, EntityDataSerializers.INT);

    private static final double RENDER_DISTANCE_SQR = 128.0 * 128.0;

    private final SingularityForces forces = new SingularityForces(this);
    private UUID ownerId;
    /** Client only: tickCount at which the current phase was received. */
    private int phaseStartTick;

    public SingularityEntity(EntityType<? extends SingularityEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    public void setOwnerId(UUID ownerId) {
        this.ownerId = ownerId;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public SingularityPhase getPhase() {
        return SingularityPhase.byId(this.entityData.get(DATA_PHASE));
    }

    private void setPhase(SingularityPhase phase) {
        this.entityData.set(DATA_PHASE, phase.ordinal());
    }

    /** Client side progress (0..1) of the current phase, for smooth animation. */
    public float getClientPhaseProgress(float partialTick) {
        float progress = (this.tickCount - this.phaseStartTick + partialTick) / (float) getPhase().duration();
        return Mth.clamp(progress, 0.0F, 1.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PHASE, 0);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor)) {
            this.phaseStartTick = this.tickCount;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level() instanceof ServerLevel serverLevel) {
            serverTick(serverLevel);
        } else {
            clientTick();
        }
    }

    private void serverTick(ServerLevel level) {
        ServerPlayer owner = resolveOwner(level);
        int age = this.tickCount;
        if (owner == null || age >= SingularityPhase.totalTicks()) {
            // Owner gone, dead, in another dimension or far away: end without the wave.
            this.discard();
            return;
        }

        SingularityPhase phase = SingularityPhase.forAge(age);
        if (phase != getPhase()) {
            setPhase(phase);
            onPhaseStart(level, owner, phase);
        }

        if (phase == SingularityPhase.DONE) {
            return;
        }

        float progress = (age - phase.startTick()) / (float) phase.duration();
        forces.tick(level, owner, age, SingularityVisuals.pullStrength(phase, progress));

        int activeEnd = SingularityStats.CHARGE_TICKS + SingularityStats.ACTIVE_TICKS;
        if (age >= SingularityStats.CHARGE_TICKS && age <= activeEnd
                && (age - SingularityStats.CHARGE_TICKS) % SingularityStats.DAMAGE_INTERVAL == 0) {
            forces.pulse(level, owner);
            level.playSound(null, getX(), getY(0.5), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.PLAYERS, 0.7F, 0.5F);
        }

        if (phase == SingularityPhase.ACTIVE && age % SingularityStats.AMBIENT_SOUND_INTERVAL == 0) {
            level.playSound(null, getX(), getY(0.5), getZ(), SoundEvents.BEACON_AMBIENT,
                    SoundSource.PLAYERS, 0.9F, 0.5F);
            level.playSound(null, getX(), getY(0.5), getZ(), SoundEvents.PORTAL_AMBIENT,
                    SoundSource.PLAYERS, 0.4F, 0.6F);
        }
    }

    private void onPhaseStart(ServerLevel level, ServerPlayer owner, SingularityPhase phase) {
        double x = getX();
        double y = getY(0.5);
        double z = getZ();
        switch (phase) {
            case ACTIVE -> level.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 0.5F);
            case COLLAPSE -> {
                level.playSound(null, x, y, z, SoundEvents.RESPAWN_ANCHOR_DEPLETE, SoundSource.PLAYERS, 1.0F, 0.5F);
                level.playSound(null, x, y, z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 1.0F, 0.6F);
            }
            case DONE -> {
                forces.wave(level, owner);
                if (Ascension.isEquippedAscended(owner, ModItems.HEART_OF_SINGULARITY)) {
                    AscensionEffectEntity.spawn(level, AscensionEffectType.SUPERNOVA, new Vec3(x, y, z), Vec3.ZERO,
                            12.0F, 46, owner);
                }
                level.playSound(null, x, y, z, SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 0.7F);
                level.playSound(null, x, y, z, SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 0.5F, 1.5F);
            }
            default -> {
            }
        }
    }

    private void clientTick() {
        Vec3 center = new Vec3(getX(), getY(0.5), getZ());
        SingularityParticles.tick(this.level(), center, getPhase(), getClientPhaseProgress(0.0F), this.tickCount, this.random);
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null) {
            return null;
        }
        if (!(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        double maxDistance = SingularityStats.MAX_OWNER_DISTANCE;
        if (!player.isAlive() || player.isSpectator() || player.distanceToSqr(this) > maxDistance * maxDistance) {
            return null;
        }
        return player;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isAttackable() {
        return false;
    }

    @Override
    public boolean isPushedByFluid() {
        return false;
    }

    /** The wave ring is much larger than the 1x1 hit box, so culling must use the visual extent. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(SingularityStats.WAVE_RADIUS + 1.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < RENDER_DISTANCE_SQR;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
    }
}