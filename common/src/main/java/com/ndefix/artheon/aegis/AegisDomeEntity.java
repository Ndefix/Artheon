package com.ndefix.artheon.aegis;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.registry.ModItems;
import net.minecraft.world.phys.Vec3;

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
 * The dome. The entity origin (its feet) is the center of the dome's base, on the ground.
 * The server runs all logic; the only synchronized value is the current phase, which changes twice per lifetime.
 * Clients draw the dome and spawn particles from it locally.
 * Not saved to disk: after a chunk unload or restart it simply disappears (the item cooldown stays).
 */
public class AegisDomeEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(AegisDomeEntity.class, EntityDataSerializers.INT);

    private static final double RENDER_DISTANCE_SQR = 128.0 * 128.0;

    private final AegisForces forces = new AegisForces(this);
    private UUID ownerId;
    /** Server only: the opening burst runs once, on the first tick. */
    private boolean burstDone;
    /** Client only: tickCount at which the current phase was received. */
    private int phaseStartTick;
    /** Client only: the ring of particles at the opening is spawned once. */
    private boolean clientBurstDone;

    public AegisDomeEntity(EntityType<? extends AegisDomeEntity> type, Level level) {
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

    public AegisPhase getPhase() {
        return AegisPhase.byId(this.entityData.get(DATA_PHASE));
    }

    private void setPhase(AegisPhase phase) {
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
        if (owner == null || age >= AegisPhase.totalTicks()) {
            // Owner gone, dead, in another dimension or far away: drop the dome.
            this.discard();
            return;
        }

        if (!burstDone) {
            burstDone = true;
            forces.burst(level);
            if (Ascension.isEquippedAscended(owner, ModItems.AEGIS_OF_THE_UNBROKEN)) {
                AscensionEffectEntity.spawn(level, AscensionEffectType.AEGIS_CROWN, position(), Vec3.ZERO,
                        (float) AegisStats.RADIUS, AegisStats.APPEAR_TICKS + AegisStats.ACTIVE_TICKS, owner);
            }
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.SHIELD_BLOCK, SoundSource.PLAYERS, 1.0F, 0.7F);
        }

        AegisPhase phase = AegisPhase.forAge(age);
        if (phase != getPhase()) {
            setPhase(phase);
            onPhaseStart(level, phase);
        }
        if (phase != AegisPhase.FADE) {
            forces.tick(level, owner, age);
        }
    }

    private void onPhaseStart(ServerLevel level, AegisPhase phase) {
        if (phase == AegisPhase.FADE) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_DEACTIVATE, SoundSource.PLAYERS, 0.8F, 1.5F);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 1.0F, 1.2F);
        }
    }

    /** Light particles only; addParticle already honours the player's particle setting. */
    private void clientTick() {
        AegisPhase phase = getPhase();
        double radius = AegisStats.RADIUS;

        if (phase == AegisPhase.FADE) {
            // The dome shatters: shards from the surface drift outwards and sink.
            for (int i = 0; i < 4; i++) {
                double height = this.random.nextDouble();
                double angle = this.random.nextDouble() * Math.PI * 2.0;
                double flat = Math.sqrt(1.0 - height * height);
                double cos = Math.cos(angle) * flat;
                double sin = Math.sin(angle) * flat;
                this.level().addParticle(ParticleTypes.END_ROD,
                        getX() + cos * radius, getY() + height * radius, getZ() + sin * radius,
                        cos * 0.06, -0.03, sin * 0.06);
            }
            return;
        }

        if (!clientBurstDone) {
            clientBurstDone = true;
            int count = 40;
            for (int i = 0; i < count; i++) {
                double angle = Math.PI * 2.0 * i / count;
                double cos = Math.cos(angle);
                double sin = Math.sin(angle);
                this.level().addParticle(ParticleTypes.END_ROD,
                        getX() + cos * 0.6, getY() + 0.15, getZ() + sin * 0.6, cos * 0.45, 0.02, sin * 0.45);
            }
        }

        // Sparkles on the dome's surface (uniform on a hemisphere: the height is uniform).
        for (int i = 0; i < 2; i++) {
            double height = this.random.nextDouble();
            double angle = this.random.nextDouble() * Math.PI * 2.0;
            double flat = Math.sqrt(1.0 - height * height);
            this.level().addParticle(ParticleTypes.END_ROD,
                    getX() + Math.cos(angle) * flat * radius, getY() + height * radius,
                    getZ() + Math.sin(angle) * flat * radius, 0.0, 0.01, 0.0);
        }

        // Blue flames rising along the base.
        double angle = this.random.nextDouble() * Math.PI * 2.0;
        double edge = radius * (0.92 + 0.08 * this.random.nextDouble());
        this.level().addParticle(ParticleTypes.SOUL_FIRE_FLAME,
                getX() + Math.cos(angle) * edge, getY() + 0.05, getZ() + Math.sin(angle) * edge, 0.0, 0.04, 0.0);
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null) {
            return null;
        }
        if (!(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        double maxDistance = AegisStats.MAX_OWNER_DISTANCE;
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

    /** The dome is much larger than the 1x1 hit box, so culling must use the visual extent. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(AegisStats.RADIUS + 1.0);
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