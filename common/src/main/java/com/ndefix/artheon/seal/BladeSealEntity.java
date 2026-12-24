package com.ndefix.artheon.seal;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.registry.ModItems;

import net.minecraft.core.particles.ParticleTypes;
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

import java.util.UUID;

/**
 * The circle above the target area. The server runs all logic; the only synchronized value is the current phase,
 * which changes twice per lifetime. Clients draw the circle and spawn particles from it locally.
 * Not saved to disk: after a chunk unload or restart it simply disappears (the item cooldown stays).
 */
public class BladeSealEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(BladeSealEntity.class, EntityDataSerializers.INT);

    private static final double RENDER_DISTANCE_SQR = 128.0 * 128.0;

    private final BladeSealStrikes strikes = new BladeSealStrikes(this);
    private UUID ownerId;
    /** Client only: tickCount at which the current phase was received. */
    private int phaseStartTick;

    public BladeSealEntity(EntityType<? extends BladeSealEntity> type, Level level) {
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

    public BladeSealPhase getPhase() {
        return BladeSealPhase.byId(this.entityData.get(DATA_PHASE));
    }

    private void setPhase(BladeSealPhase phase) {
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
        if (owner == null || age >= BladeSealPhase.totalTicks()) {
            // Owner gone, dead, in another dimension or far away: close the seal.
            this.discard();
            return;
        }

        BladeSealPhase phase = BladeSealPhase.forAge(age);
        if (phase != getPhase()) {
            setPhase(phase);
            onPhaseStart(level, phase);
            if (phase == BladeSealPhase.FADE
                    && Ascension.isEquippedAscended(owner, ModItems.SEAL_OF_A_HUNDRED_BLADES)) {
                AscensionEffectEntity.spawnJudgement(level, owner, this);
            }
        }
        if (phase == BladeSealPhase.ACTIVE) {
            strikes.tick(level, owner, age);
        }
    }

    private void onPhaseStart(ServerLevel level, BladeSealPhase phase) {
        double x = getX();
        double y = getY(0.5);
        double z = getZ();
        switch (phase) {
            case ACTIVE -> level.playSound(null, x, y, z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 1.0F, 1.3F);
            case FADE -> level.playSound(null, x, y, z, SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 1.3F);
            default -> {
            }
        }
    }

    /** A few light particles along the rim; addParticle already honours the player's particle setting. */
    private void clientTick() {
        if (getPhase() != BladeSealPhase.ACTIVE) {
            return;
        }
        double y = getY(0.5);
        for (int i = 0; i < 2; i++) {
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double radius = BladeSealStats.RADIUS * (0.6 + 0.4 * this.random.nextDouble());
            this.level().addParticle(ParticleTypes.END_ROD,
                    getX() + Math.cos(angle) * radius, y, getZ() + Math.sin(angle) * radius, 0.0, -0.03, 0.0);
        }
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null) {
            return null;
        }
        if (!(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        double maxDistance = BladeSealStats.MAX_OWNER_DISTANCE;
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

    /** The circle is much larger than the 1x1 hit box, so culling must use the visual extent. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(BladeSealStats.RADIUS + 1.0);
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