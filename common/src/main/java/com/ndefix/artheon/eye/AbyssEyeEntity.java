package com.ndefix.artheon.eye;

import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.upgrade.UpgradeEffects;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The eye floating above its owner. The server picks targets and deals damage; clients only animate it.
 * The entity position is the owner's feet, the visible eye is placed relative to the owner's smooth position.
 * Not saved to disk: after a chunk unload or restart it simply disappears (the item cooldown stays).
 */
public class AbyssEyeEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(AbyssEyeEntity.class, EntityDataSerializers.INT);
    /** Network id of the locked mob, -1 when none. */
    private static final EntityDataAccessor<Integer> DATA_TARGET =
            SynchedEntityData.defineId(AbyssEyeEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_ASCENDED =
            SynchedEntityData.defineId(AbyssEyeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(AbyssEyeEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final int AIM_MEMORY_TICKS = 14;

    // Server only.
    private int activeTicks = AbyssEyeStats.ACTIVE_TICKS;
    private int nextLockTick;
    private int fireTick;
    private int lockedId = -1;

    // Both sides.
    private double hover;
    private double previousHover;

    // Client only.
    private int phaseStartTick;
    private int lockStartTick;
    private float gazeYaw;
    private float previousGazeYaw;
    private float gazePitch;
    private float previousGazePitch;
    private boolean gazeReady;
    private Vec3 lastAim;
    private int aimMemory;

    public AbyssEyeEntity(EntityType<? extends AbyssEyeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    /** Call before the entity is added to the level. */
    public void setup(UUID ownerId, int activeTicks, boolean ascended) {
        this.activeTicks = activeTicks;
        this.entityData.set(DATA_OWNER, Optional.of(ownerId));
        this.entityData.set(DATA_ASCENDED, ascended);
    }

    public UUID getOwnerId() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    public boolean isAscended() {
        return this.entityData.get(DATA_ASCENDED);
    }

    public AbyssEyePhase getPhase() {
        return AbyssEyePhase.byId(this.entityData.get(DATA_PHASE));
    }

    public int getTargetId() {
        return this.entityData.get(DATA_TARGET);
    }

    /** Client side: ticks since the current phase started. */
    public float getPhaseTime(float partialTick) {
        return this.tickCount - this.phaseStartTick + partialTick;
    }

    /** Client side: 0..1 progress of the lock-on telegraph. */
    public float getLockProgress(float partialTick) {
        return Mth.clamp((this.tickCount - this.lockStartTick + partialTick) / AbyssEyeStats.LOCK_TICKS, 0.0F, 1.0F);
    }

    public float getGazeYaw(float partialTick) {
        return this.previousGazeYaw + wrap(this.gazeYaw - this.previousGazeYaw) * partialTick;
    }

    public float getGazePitch(float partialTick) {
        return Mth.lerp(partialTick, this.previousGazePitch, this.gazePitch);
    }

    /** False until the first tick has placed the eye. */
    public boolean isPlaced() {
        return this.hover > 0.0;
    }

    public Vec3 center(Player owner, float partialTick) {
        double height = Mth.lerp((double) partialTick, this.previousHover, this.hover);
        double bob = Math.sin((this.tickCount + partialTick) * 0.08) * 0.12;
        return owner.getPosition(partialTick).add(0.0, height + bob, 0.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_PHASE, 0);
        builder.define(DATA_TARGET, -1);
        builder.define(DATA_ASCENDED, false);
        builder.define(DATA_OWNER, Optional.empty());
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> accessor) {
        super.onSyncedDataUpdated(accessor);
        if (DATA_PHASE.equals(accessor)) {
            this.phaseStartTick = this.tickCount;
        } else if (DATA_TARGET.equals(accessor)) {
            this.lockStartTick = this.tickCount;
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

    private void updateHover(Player owner) {
        double wanted = AbyssEyeGeometry.hoverHeight(this.level(), owner);
        if (this.hover <= 0.0) {
            this.hover = wanted;
        }
        this.previousHover = this.hover;
        this.hover += (wanted - this.hover) * 0.3;
    }

    // ------------------------------------------------------------------------------------------------------
    // Server
    // ------------------------------------------------------------------------------------------------------

    private void serverTick(ServerLevel level) {
        ServerPlayer owner = resolveOwner(level);
        int age = this.tickCount;
        if (owner == null || age >= AbyssEyePhase.totalTicks(this.activeTicks)) {
            this.discard();
            return;
        }
        this.setPos(owner.getX(), owner.getY(), owner.getZ());
        updateHover(owner);

        AbyssEyePhase phase = AbyssEyePhase.forAge(age, this.activeTicks);
        if (phase != getPhase()) {
            this.entityData.set(DATA_PHASE, phase.ordinal());
            onPhaseStart(level, owner, phase);
        }

        if (phase == AbyssEyePhase.ACTIVE) {
            attack(level, owner, age);
        } else if (phase == AbyssEyePhase.FINALE) {
            int finaleStart = AbyssEyeStats.SUMMON_TICKS + AbyssEyeStats.OPENING_TICKS + this.activeTicks;
            if (age - finaleStart == AbyssEyeStats.FINALE_FIRE_TICK) {
                volley(level, owner);
            }
        }
    }

    private void attack(ServerLevel level, ServerPlayer owner, int age) {
        if (this.lockedId >= 0) {
            if (!(level.getEntity(this.lockedId) instanceof Mob mob) || !mob.isAlive()) {
                unlock();
                this.nextLockTick = age + AbyssEyeStats.RETRY_TICKS;
            } else if (age >= this.fireTick) {
                fire(level, owner, mob);
                unlock();
                this.nextLockTick = age + AbyssEyeStats.SHOT_INTERVAL - AbyssEyeStats.LOCK_TICKS;
            }
            return;
        }
        if (age < this.nextLockTick) {
            return;
        }
        List<Mob> targets = AbyssEyeTargeting.visibleTargets(level, this, center(owner, 1.0F), 1);
        if (targets.isEmpty()) {
            this.nextLockTick = age + AbyssEyeStats.RETRY_TICKS;
            return;
        }
        Mob mob = targets.get(0);
        this.lockedId = mob.getId();
        this.fireTick = age + AbyssEyeStats.LOCK_TICKS;
        this.entityData.set(DATA_TARGET, this.lockedId);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, AbyssEyeStats.LOCK_TICKS + 12, 0), owner);
        play(level, center(owner, 1.0F), SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 0.5F);
    }

    private void unlock() {
        this.lockedId = -1;
        this.entityData.set(DATA_TARGET, -1);
    }

    private void fire(ServerLevel level, ServerPlayer owner, Mob mainTarget) {
        Vec3 center = center(owner, 1.0F);
        // The target may have walked behind a wall during the telegraph.
        if (!AbyssEyeTargeting.canSee(level, this, center, SingularityTargeting.centerOf(mainTarget))) {
            return;
        }
        // Picked before the first hit, so a dying main target does not change the list.
        List<Mob> others = isAscended()
                ? AbyssEyeTargeting.visibleTargets(level, this, center, 3)
                : List.of();

        strike(level, owner, center, mainTarget, 0, false, AbyssEyeStats.BEAM_DAMAGE);
        int index = 1;
        for (Mob mob : others) {
            if (mob != mainTarget && index <= 2) {
                strike(level, owner, center, mob, index++, false, AbyssEyeStats.SIDE_BEAM_DAMAGE);
            }
        }
        play(level, center, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.7F, 1.6F);
        play(level, center, SoundEvents.AMETHYST_BLOCK_RESONATE, 1.0F, 0.6F);
    }

    /** The last glare: one heavy beam at every visible monster, up to a limit. */
    private void volley(ServerLevel level, ServerPlayer owner) {
        Vec3 center = center(owner, 1.0F);
        List<Mob> targets = AbyssEyeTargeting.visibleTargets(level, this, center, AbyssEyeStats.FINALE_MAX_TARGETS);
        for (Mob mob : targets) {
            strike(level, owner, center, mob, 0, true, AbyssEyeStats.FINALE_DAMAGE);
        }
        play(level, center, SoundEvents.WARDEN_SONIC_BOOM, 1.2F, 0.8F);
        play(level, center, SoundEvents.GENERIC_EXPLODE, 0.6F, 1.4F);
        level.sendParticles(ParticleTypes.END_ROD, center.x, center.y, center.z, 40, 0.2, 0.2, 0.2, 0.4);
    }

    private void strike(ServerLevel level, ServerPlayer owner, Vec3 center, Mob mob, int sourceIndex,
                        boolean finale, float baseDamage) {
        Vec3 impact = SingularityTargeting.centerOf(mob);
        AbyssBeamEntity.spawn(level, this, center, impact, sourceIndex, finale);
        float amount = baseDamage * UpgradeEffects.damageMultiplier(owner, ModItems.EYE_OF_THE_ABYSS);
        mob.hurt(AbyssEyeDamage.create(level, this, owner), amount);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, impact.x, impact.y, impact.z, 16, 0.2, 0.3, 0.2, 0.15);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, impact.x, impact.y, impact.z, 6, 0.2, 0.2, 0.2, 0.05);
    }

    private void onPhaseStart(ServerLevel level, ServerPlayer owner, AbyssEyePhase phase) {
        Vec3 center = center(owner, 1.0F);
        switch (phase) {
            case OPENING -> {
                play(level, center, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 0.5F);
                play(level, center, SoundEvents.BEACON_ACTIVATE, 1.0F, 0.6F);
            }
            case FINALE -> {
                unlock();
                play(level, center, SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.2F);
            }
            case CLOSING -> {
                play(level, center, SoundEvents.BEACON_DEACTIVATE, 1.0F, 0.6F);
                play(level, center, SoundEvents.RESPAWN_ANCHOR_DEPLETE, 0.8F, 0.7F);
            }
            default -> {
            }
        }
    }

    private void play(ServerLevel level, Vec3 pos, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        level.playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    private void play(ServerLevel level, Vec3 pos, net.minecraft.core.Holder<net.minecraft.sounds.SoundEvent> sound,
                      float volume, float pitch) {
        play(level, pos, sound.value(), volume, pitch);
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        UUID ownerId = getOwnerId();
        if (ownerId == null || !(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        return player.isAlive() && !player.isSpectator() ? player : null;
    }

    // ------------------------------------------------------------------------------------------------------
    // Client (common classes only: no client imports)
    // ------------------------------------------------------------------------------------------------------

    private void clientTick() {
        UUID ownerId = getOwnerId();
        Player owner = ownerId == null ? null : this.level().getPlayerByUUID(ownerId);
        if (owner == null) {
            return;
        }
        updateHover(owner);
        Vec3 center = center(owner, 1.0F);
        updateGaze(owner, center);
        spawnParticles(center);
    }

    private void updateGaze(Player owner, Vec3 center) {
        Entity target = getTargetId() >= 0 ? this.level().getEntity(getTargetId()) : null;
        if (target != null) {
            this.lastAim = SingularityTargeting.centerOf(target);
            this.aimMemory = AIM_MEMORY_TICKS;
        } else if (this.aimMemory > 0) {
            this.aimMemory--;
        }

        float yaw;
        float pitch;
        if (this.aimMemory > 0 && this.lastAim != null) {
            Vec3 delta = this.lastAim.subtract(center);
            yaw = (float) Math.atan2(delta.x, delta.z);
            pitch = (float) Math.atan2(-delta.y, Math.sqrt(delta.x * delta.x + delta.z * delta.z));
        } else {
            // Idle: the eye scans around the direction the owner is facing.
            yaw = -owner.getViewYRot(1.0F) * Mth.DEG_TO_RAD + Mth.sin(this.tickCount * 0.05F) * 1.1F;
            pitch = 0.3F + Mth.sin(this.tickCount * 0.083F) * 0.15F;
        }

        if (!this.gazeReady) {
            this.gazeReady = true;
            this.gazeYaw = yaw;
            this.gazePitch = pitch;
        }
        this.previousGazeYaw = this.gazeYaw;
        this.previousGazePitch = this.gazePitch;
        this.gazeYaw += wrap(yaw - this.gazeYaw) * 0.35F;
        this.gazePitch += (pitch - this.gazePitch) * 0.35F;
    }

    private void spawnParticles(Vec3 center) {
        AbyssEyePhase phase = getPhase();
        if (phase == AbyssEyePhase.SUMMON || phase == AbyssEyePhase.FINALE) {
            for (int i = 0; i < 4; i++) {
                // PORTAL particles travel from their spawn point by the given offset, i.e. into the eye.
                double dx = (this.random.nextDouble() - 0.5) * 5.0;
                double dy = (this.random.nextDouble() - 0.5) * 4.0;
                double dz = (this.random.nextDouble() - 0.5) * 5.0;
                this.level().addParticle(ParticleTypes.PORTAL, center.x, center.y, center.z, dx, dy, dz);
            }
        } else if (this.tickCount % 3 == 0) {
            this.level().addParticle(ParticleTypes.REVERSE_PORTAL,
                    center.x + (this.random.nextDouble() - 0.5) * 1.6, center.y - 0.7,
                    center.z + (this.random.nextDouble() - 0.5) * 1.6, 0.0, -0.04, 0.0);
        }
    }

    private static float wrap(float angle) {
        float result = angle % Mth.TWO_PI;
        if (result > Mth.PI) {
            result -= Mth.TWO_PI;
        } else if (result < -Mth.PI) {
            result += Mth.TWO_PI;
        }
        return result;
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

    /** The eye, its halo and the ground sigil reach far outside the hit box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(8.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128.0 * 128.0;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
    }
}
