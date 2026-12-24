package com.ndefix.artheon.dawn;

import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import com.ndefix.artheon.upgrade.Ascension;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;
import java.util.UUID;

/**
 * The bow of light, alive while the owner holds the activation key. The server counts the charge and fires the
 * arrow on release; the entity just follows its owner (position only, it is drawn relative to the owner's pose).
 * Synchronized: the state, the charge (it stops changing at full charge) and the owner, which the renderer needs.
 * Not saved to disk: it simply disappears on a chunk unload or restart.
 */
public class DawnBowEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(DawnBowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE =
            SynchedEntityData.defineId(DawnBowEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(DawnBowEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final double RENDER_DISTANCE_SQR = 128.0 * 128.0;

    /** Both sides: tickCount at which the current state was set. */
    private int stateStartTick;

    public DawnBowEntity(EntityType<? extends DawnBowEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    public void setOwnerId(UUID ownerId) {
        this.entityData.set(DATA_OWNER, Optional.ofNullable(ownerId));
    }

    public UUID getOwnerId() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public DawnBowState getState() {
        return DawnBowState.byId(this.entityData.get(DATA_STATE));
    }

    public boolean isDrawing() {
        return getState() == DawnBowState.DRAW;
    }

    /** Ticks held so far, 0..MAX_CHARGE_TICKS. */
    public int getCharge() {
        return this.entityData.get(DATA_CHARGE);
    }

    /** Client side charge (0..1), smoothed with the partial tick. */
    public float getChargeFraction(float partialTick) {
        float charge = getCharge();
        if (isDrawing()) {
            charge += partialTick;
        }
        return Mth.clamp(charge / (float) DawnArcStats.MAX_CHARGE_TICKS, 0.0F, 1.0F);
    }

    /** Client side progress (0..1) of the opening animation. */
    public float getAppearProgress(float partialTick) {
        return Mth.clamp((this.tickCount + partialTick) / (float) DawnArcStats.APPEAR_TICKS, 0.0F, 1.0F);
    }

    /** Client side progress (0..1) of the fade-out after a shot or a cancel; 0 while drawing. */
    public float getEndProgress(float partialTick) {
        if (isDrawing()) {
            return 0.0F;
        }
        return Mth.clamp((this.tickCount - this.stateStartTick + partialTick) / (float) DawnArcStats.FADE_TICKS,
                0.0F, 1.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_STATE, DawnBowState.DRAW.ordinal());
        builder.define(DATA_CHARGE, 0);
        builder.define(DATA_OWNER, Optional.empty());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_STATE.equals(accessor)) {
            this.stateStartTick = this.tickCount;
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
        if (owner == null) {
            // Owner gone, dead, in another dimension: the bow just disappears.
            this.discard();
            return;
        }
        this.setPos(owner.getX(), owner.getY(), owner.getZ());

        if (!isDrawing()) {
            if (this.tickCount - this.stateStartTick >= DawnArcStats.FADE_TICKS) {
                this.discard();
            }
            return;
        }
        if (this.tickCount >= DawnArcStats.MAX_HOLD_TICKS
                || UpgradeEffects.equipped(owner, ModItems.ARC_OF_THE_DAWN).isEmpty()) {
            cancel(level, owner);
            return;
        }

        int charge = getCharge();
        if (charge < DawnArcStats.MAX_CHARGE_TICKS) {
            charge++;
            this.entityData.set(DATA_CHARGE, charge);
            playChargeSound(level, owner, charge);
        }
    }

    /**
     * Called on the server when the key goes up.
     *
     * @return true if an arrow was loosed (the caller then starts the cooldown)
     */
    public boolean release(boolean cancelled) {
        if (!(this.level() instanceof ServerLevel level) || !isDrawing()) {
            return false;
        }
        ServerPlayer owner = resolveOwner(level);
        int charge = getCharge();
        if (owner == null || cancelled || charge < DawnArcStats.MIN_CHARGE_TICKS || !fire(level, owner, charge)) {
            cancel(level, owner);
            return false;
        }
        this.entityData.set(DATA_STATE, DawnBowState.FIRED.ordinal());
        return true;
    }

    private void cancel(ServerLevel level, ServerPlayer owner) {
        this.entityData.set(DATA_STATE, DawnBowState.CANCELLED.ordinal());
        if (owner != null) {
            Vec3 pos = DawnArcGeometry.frame(owner, 1.0F).center();
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 0.8F, 1.4F);
            level.sendParticles(ParticleTypes.END_ROD, pos.x, pos.y, pos.z, 6, 0.3, 0.3, 0.3, 0.02);
        }
    }

    private boolean fire(ServerLevel level, ServerPlayer owner, int charge) {
        float power = DawnArcStats.power(charge);
        DawnArcGeometry.Frame frame = DawnArcGeometry.frame(owner, 1.0F);

        // The arrow starts where the bolt is shown on the bow. If something stands between the eye and the bow
        // (a wall right in front of the player), it starts just in front of the player instead.
        Vec3 origin = frame.nock(power).add(frame.look().scale(0.5));
        if (!SingularityTargeting.hasLineOfSight(level, owner, frame.eye(), origin)) {
            origin = frame.eye().add(frame.look().scale(0.3));
        }

        DawnArrowEntity arrow = ModEntities.DAWN_ARROW.create(level);
        if (arrow == null) {
            return false;
        }
        arrow.moveTo(origin.x, origin.y, origin.z, 0.0F, 0.0F);
        arrow.launch(owner.getUUID(), aimDirection(level, owner, frame, origin), power);
        arrow.addPierce((int) UpgradeEffects.total(
                UpgradeEffects.equipped(owner, ModItems.ARC_OF_THE_DAWN), UpgradeStat.PIERCE));
        if (power >= 0.6F && Ascension.isEquippedAscended(owner, ModItems.ARC_OF_THE_DAWN)) {
            arrow.enableSunburst();
        }
        level.addFreshEntity(arrow);

        DawnArcEffects.muzzle(level, origin, power);
        return true;
    }

    /** From the bow to the point under the crosshair (a block, or CONVERGE_DISTANCE away). Never loads chunks. */
    private static Vec3 aimDirection(ServerLevel level, ServerPlayer owner, DawnArcGeometry.Frame frame, Vec3 origin) {
        Vec3 look = frame.look();
        Vec3 end = frame.eye().add(look.scale(DawnArcStats.CONVERGE_DISTANCE));
        if (!level.hasChunkAt(BlockPos.containing(end))) {
            return look;
        }
        BlockHitResult hit = level.clip(new ClipContext(frame.eye(), end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, owner));
        Vec3 target = hit.getType() == HitResult.Type.MISS ? end : hit.getLocation();
        Vec3 toTarget = target.subtract(origin);
        double minDistance = DawnArcStats.MIN_AIM_DISTANCE;
        return toTarget.lengthSqr() < minDistance * minDistance ? look : toTarget.normalize();
    }

    private void playChargeSound(ServerLevel level, ServerPlayer owner, int charge) {
        if (charge >= DawnArcStats.MAX_CHARGE_TICKS) {
            Vec3 pos = DawnArcGeometry.frame(owner, 1.0F).center();
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.BEACON_ACTIVATE, SoundSource.PLAYERS, 0.6F, 2.0F);
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8F, 1.8F);
        } else if (charge % DawnArcStats.CHARGE_SOUND_INTERVAL == 0) {
            Vec3 pos = DawnArcGeometry.frame(owner, 1.0F).center();
            float power = DawnArcStats.power(charge);
            level.playSound(null, pos.x, pos.y, pos.z, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS,
                    0.35F + 0.35F * power, 0.6F + 1.2F * power);
        }
    }

    /** Light flowing into the string; addParticle already honours the player's particle setting. */
    private void clientTick() {
        if (!isDrawing()) {
            return;
        }
        UUID ownerId = getOwnerId();
        Player owner = ownerId == null ? null : this.level().getPlayerByUUID(ownerId);
        if (owner == null) {
            return;
        }
        float fraction = getChargeFraction(0.0F);
        DawnArcEffects.charge(this.level(), DawnArcGeometry.frame(owner, 1.0F).nock(fraction), fraction,
                this.tickCount, this.random);
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        UUID ownerId = getOwnerId();
        if (ownerId == null || !(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        return player.isAlive() && !player.isSpectator() ? player : null;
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

    /** The bow floats up to ~4 blocks from the entity position (the owner's feet), far outside the 0.5 hit box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(6.0);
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