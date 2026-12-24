package com.ndefix.artheon.storm;

import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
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
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * One lightning arc of the Stormcaller's Sigil: a bolt from the entity position to a target point.
 * The first arc falls from above the aimed mob; every next one jumps from the previous victim to the nearest
 * hostile mob. The chain is carried by the arcs themselves: an arc hits its target on its first tick and
 * creates the next arc after HOP_DELAY_TICKS, so no controller entity or custom packet is needed.
 * Synchronized: the end point (as an offset) and the hop index. Clients draw the bolt and spawn particles locally.
 * Not saved to disk (a chain is over in about a second).
 */
public class StormArcEntity extends Entity {

    private static final EntityDataAccessor<Vector3f> DATA_OFFSET =
            SynchedEntityData.defineId(StormArcEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_HOP =
            SynchedEntityData.defineId(StormArcEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_PIXEL =
            SynchedEntityData.defineId(StormArcEntity.class, EntityDataSerializers.BOOLEAN);

    private static final double RENDER_DISTANCE_SQR = 128.0 * 128.0;

    // Server only.
    private UUID ownerId;
    private UUID targetId;
    /** Shared by all arcs of one chain; at most MAX_TARGETS entries. */
    private Set<UUID> hitTargets = new HashSet<>();
    private boolean struck;
    private boolean chained;
    /** Tempest strikes do not jump and deal less damage. */
    private boolean single;

    // Client only.
    private boolean clientBurstDone;

    public StormArcEntity(EntityType<? extends StormArcEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    /** Call before the entity is added to the level. The arc strikes the mob with the given UUID. */
    public void launch(UUID ownerId, UUID targetId, Vec3 start, Vec3 end, int hop, Set<UUID> hitTargets) {
        this.ownerId = ownerId;
        this.targetId = targetId;
        this.hitTargets = hitTargets;
        this.hitTargets.add(targetId);
        this.moveTo(start.x, start.y, start.z, 0.0F, 0.0F);
        // Relative to the entity: small numbers keep float precision far away from the world origin.
        this.entityData.set(DATA_OFFSET,
                new Vector3f((float) (end.x - start.x), (float) (end.y - start.y), (float) (end.z - start.z)));
        this.entityData.set(DATA_HOP, hop);
    }

    public void makeSingleStrike() {
        this.single = true;
        this.entityData.set(DATA_PIXEL, true);
    }

    public boolean isPixelStrike() {
        return this.entityData.get(DATA_PIXEL);
    }
    /** Vector from the entity position (bolt start) to the impact point. */
    public Vec3 getOffset() {
        Vector3f offset = this.entityData.get(DATA_OFFSET);
        return new Vec3(offset.x(), offset.y(), offset.z());
    }

    /** 0 for the aimed target, 1 for the first jump, and so on. */
    public int getHop() {
        return this.entityData.get(DATA_HOP);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OFFSET, new Vector3f());
        builder.define(DATA_HOP, 0);
        builder.define(DATA_PIXEL, false);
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
        if (this.tickCount >= StormcallerStats.ARC_LIFETIME_TICKS) {
            this.discard();
            return;
        }

        if (!struck) {
            struck = true;
            ServerPlayer owner = resolveOwner(level);
            if (owner == null) {
                // Owner gone, dead or in another dimension: the chain simply ends.
                this.discard();
                return;
            }
            strike(level, owner);
        }

        if (!chained && this.tickCount >= StormcallerStats.HOP_DELAY_TICKS) {
            chained = true;
            ServerPlayer owner = resolveOwner(level);
            if (owner != null) {
                chain(level, owner);
            }
        }
    }

    private void strike(ServerLevel level, ServerPlayer owner) {
        int hop = getHop();
        Vec3 impact = this.position().add(getOffset());

        if (level.getEntity(targetId) instanceof Mob mob && mob.isAlive()) {
            float amount = StormcallerDamage.amount(hop)
                    * UpgradeEffects.damageMultiplier(owner, ModItems.STORMCALLERS_SIGIL);
            mob.hurt(StormcallerDamage.create(level, this, owner), single ? amount * 0.6F : amount);
        }

        level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_IMPACT,
                SoundSource.PLAYERS, 0.8F, Math.min(1.9F, 1.0F + 0.08F * hop));
        if (hop == 0 && !single) {
            level.playSound(null, impact.x, impact.y, impact.z, SoundEvents.LIGHTNING_BOLT_THUNDER,
                    SoundSource.PLAYERS, 1.2F, 1.3F);
        }
    }

    private void chain(ServerLevel level, ServerPlayer owner) {
        int nextHop = getHop() + 1;
        int maxTargets = StormcallerStats.MAX_TARGETS + (int) UpgradeEffects.total(
                UpgradeEffects.equipped(owner, ModItems.STORMCALLERS_SIGIL), UpgradeStat.TARGETS);
        if (single || nextHop >= maxTargets) {
            return;
        }

        Vec3 from = this.position().add(getOffset());
        Mob next = StormcallerTargeting.findNext(level, this, from, hitTargets);
        if (next == null) {
            return;
        }
        StormArcEntity arc = ModEntities.STORM_ARC.create(level);
        if (arc == null) {
            return;
        }
        arc.launch(ownerId, next.getUUID(), from, SingularityTargeting.centerOf(next), nextHop, hitTargets);
        level.addFreshEntity(arc);
    }

    /** Sparks along the bolt and a burst at the impact point, once. addParticle honours the player's particle setting. */
    private void clientTick() {
        if (clientBurstDone) {
            return;
        }
        Vec3 offset = getOffset();
        if (offset.lengthSqr() < 1.0E-4) {
            return; // synchronized data has not arrived yet
        }
        clientBurstDone = true;

        Vec3 start = this.position();
        int sparks = Mth.clamp((int) (offset.length() * 2.0), 6, 30);
        for (int i = 0; i < sparks; i++) {
            double t = this.random.nextDouble();
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK,
                    start.x + offset.x * t + (this.random.nextDouble() - 0.5) * 0.5,
                    start.y + offset.y * t + (this.random.nextDouble() - 0.5) * 0.5,
                    start.z + offset.z * t + (this.random.nextDouble() - 0.5) * 0.5,
                    (this.random.nextDouble() - 0.5) * 0.4, (this.random.nextDouble() - 0.5) * 0.4,
                    (this.random.nextDouble() - 0.5) * 0.4);
        }

        Vec3 end = start.add(offset);
        for (int i = 0; i < 10; i++) {
            this.level().addParticle(ParticleTypes.ELECTRIC_SPARK, end.x, end.y, end.z,
                    (this.random.nextDouble() - 0.5) * 1.6, (this.random.nextDouble() - 0.2) * 1.2,
                    (this.random.nextDouble() - 0.5) * 1.6);
        }
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null) {
            return null;
        }
        if (!(level.getEntity(ownerId) instanceof ServerPlayer player)) {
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

    /** The bolt is much longer than the 0.5 hit box, so culling must use the box around the whole bolt. */
    @Override
    public AABB getBoundingBoxForCulling() {
        Vec3 start = this.position();
        return new AABB(start, start.add(getOffset())).inflate(1.5);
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
