package com.ndefix.artheon.ascension;

import com.ndefix.artheon.registry.ModEntities;
import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.seal.BladeSealDamage;
import com.ndefix.artheon.seal.BladeSealTargeting;
import com.ndefix.artheon.singularity.SingularityDamage;
import com.ndefix.artheon.singularity.SingularityTargeting;
import com.ndefix.artheon.storm.StormArcEntity;
import com.ndefix.artheon.storm.StormcallerTargeting;
import com.ndefix.artheon.dawn.DawnArcDamage;
import com.ndefix.artheon.dawn.DawnArcTargeting;
import com.ndefix.artheon.upgrade.UpgradeEffects;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * One short-lived effect of an ascended ability. The server owns lifetime and damage; clients only draw it
 * (AscensionEffectRenderer). Not saved to disk and never loads chunks.
 */
public class AscensionEffectEntity extends Entity {

    private static final EntityDataAccessor<Integer> DATA_TYPE =
            SynchedEntityData.defineId(AscensionEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_LIFETIME =
            SynchedEntityData.defineId(AscensionEffectEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_RADIUS =
            SynchedEntityData.defineId(AscensionEffectEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Vector3f> DATA_OFFSET =
            SynchedEntityData.defineId(AscensionEffectEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Optional<UUID>> DATA_OWNER =
            SynchedEntityData.defineId(AscensionEffectEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    /** Tick at which the delayed damage happens. The renderer uses the same values. */
    public static final int SUPERNOVA_DETONATION = 16;
    public static final int JUDGEMENT_IMPACT = 14;
    /** Later than the 10 tick damage immunity window of the arrow hit. */
    private static final int SUNBURST_DAMAGE_TICK = 11;
    private static final int TEMPEST_INTERVAL = 12;
    private static final double TEMPEST_RADIUS = 7.0;

    public AscensionEffectEntity(EntityType<? extends AscensionEffectEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    /** owner may be null only for purely visual effects. */
    public static void spawn(ServerLevel level, AscensionEffectType type, Vec3 pos, Vec3 offset, float radius,
                             int lifetime, ServerPlayer owner) {
        AscensionEffectEntity effect = ModEntities.ASCENSION_EFFECT.create(level);
        if (effect == null) {
            return;
        }
        effect.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        effect.entityData.set(DATA_TYPE, type.ordinal());
        effect.entityData.set(DATA_LIFETIME, lifetime);
        effect.entityData.set(DATA_RADIUS, radius);
        effect.entityData.set(DATA_OFFSET, offset.toVector3f());
        effect.entityData.set(DATA_OWNER, Optional.ofNullable(owner == null ? null : owner.getUUID()));
        level.addFreshEntity(effect);
    }

    /** The judgement lands on the ground below the seal; the offset stores the seal's height above it. */
    public static void spawnJudgement(ServerLevel level, ServerPlayer owner, Entity seal) {
        Vec3 top = SingularityTargeting.centerOf(seal);
        BlockHitResult hit = level.clip(new ClipContext(top, top.add(0.0, -20.0, 0.0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, seal));
        Vec3 ground = hit.getType() == HitResult.Type.MISS ? top.add(0.0, -8.0, 0.0) : hit.getLocation().add(0.0, 0.05, 0.0);
        spawn(level, AscensionEffectType.JUDGEMENT, ground, new Vec3(0.0, top.y - ground.y, 0.0), 4.5F, 40, owner);
        level.playSound(null, ground.x, ground.y, ground.z, SoundEvents.WARDEN_SONIC_CHARGE, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    public AscensionEffectType getEffectType() {
        return AscensionEffectType.byId(this.entityData.get(DATA_TYPE));
    }

    public int getLifetime() {
        return this.entityData.get(DATA_LIFETIME);
    }

    public float getRadius() {
        return this.entityData.get(DATA_RADIUS);
    }

    public Vec3 getOffset() {
        Vector3f offset = this.entityData.get(DATA_OFFSET);
        return new Vec3(offset.x(), offset.y(), offset.z());
    }

    public UUID getOwnerId() {
        return this.entityData.get(DATA_OWNER).orElse(null);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_TYPE, 0);
        builder.define(DATA_LIFETIME, 20);
        builder.define(DATA_RADIUS, 1.0F);
        builder.define(DATA_OFFSET, new Vector3f());
        builder.define(DATA_OWNER, Optional.empty());
    }

    @Override
    public void tick() {
        super.tick();
        if (!(this.level() instanceof ServerLevel level)) {
            return;
        }
        if (this.tickCount >= getLifetime()) {
            this.discard();
            return;
        }
        UUID ownerId = getOwnerId();
        ServerPlayer owner = ownerId != null && level.getEntity(ownerId) instanceof ServerPlayer player
                && player.isAlive() ? player : null;
        if (ownerId != null && owner == null) {
            this.discard();
            return;
        }

        switch (getEffectType()) {
            case RIFT_ECHO -> {
                // The player came back to the rift.
                if (owner != null && this.tickCount > 20 && owner.distanceToSqr(this) < 2.25) {
                    this.discard();
                }
            }
            case ALL_SEEING -> {
                if (owner != null) {
                    this.setPos(owner.getX(), owner.getY(), owner.getZ());
                }
            }
            case SUPERNOVA -> {
                if (this.tickCount == SUPERNOVA_DETONATION && owner != null) {
                    detonateSupernova(level, owner);
                }
            }
            case JUDGEMENT -> {
                if (this.tickCount == JUDGEMENT_IMPACT && owner != null) {
                    judgementImpact(level, owner);
                }
            }
            case TEMPEST -> {
                if (this.tickCount % TEMPEST_INTERVAL == 0 && owner != null) {
                    tempestStrike(level, owner);
                }
            }
            case SUNBURST -> {
                if (this.tickCount == SUNBURST_DAMAGE_TICK && owner != null) {
                    sunburstDamage(level, owner);
                }
            }
            default -> {
            }
        }
    }

    private List<Mob> mobsAround(ServerLevel level, double radius, java.util.function.Predicate<Mob> filter) {
        Vec3 center = this.position();
        if (!SingularityTargeting.isAreaLoaded(level, center, radius)) {
            return List.of();
        }
        AABB box = AABB.ofSize(center, radius * 2.0, radius * 2.0, radius * 2.0);
        return level.getEntitiesOfClass(Mob.class, box, mob -> filter.test(mob)
                && SingularityTargeting.centerOf(mob).distanceToSqr(center) <= radius * radius);
    }

    /** Knockback away from this effect plus a lift. */
    private void throwBack(Mob mob, double strength, double lift) {
        mob.knockback(strength, this.getX() - mob.getX(), this.getZ() - mob.getZ());
        mob.setDeltaMovement(mob.getDeltaMovement().add(0.0, lift, 0.0));
        mob.hasImpulse = true;
    }

    private void detonateSupernova(ServerLevel level, ServerPlayer owner) {
        DamageSource damage = SingularityDamage.create(level, this, owner);
        float amount = 14.0F * UpgradeEffects.damageMultiplier(owner, ModItems.HEART_OF_SINGULARITY);
        Vec3 center = this.position();
        for (Mob mob : mobsAround(level, getRadius(),
                mob -> SingularityTargeting.isValidMob(mob, center, getRadius()))) {
            mob.hurt(damage, amount);
            throwBack(mob, 1.2, 0.7);
            mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0), owner);
        }
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY(), getZ(), 80, 0.3, 0.3, 0.3, 0.6);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.4F, 0.6F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.WARDEN_SONIC_BOOM, SoundSource.PLAYERS, 1.0F, 0.5F);
    }

    private void judgementImpact(ServerLevel level, ServerPlayer owner) {
        DamageSource damage = BladeSealDamage.create(level, this, owner);
        float amount = 28.0F * UpgradeEffects.damageMultiplier(owner, ModItems.SEAL_OF_A_HUNDRED_BLADES);
        for (Mob mob : mobsAround(level, getRadius(), BladeSealTargeting::isHostile)) {
            mob.hurt(damage, amount);
            throwBack(mob, 1.0, 0.5);
        }
        level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 0.5, getZ(), 60, 1.5, 0.4, 1.5, 0.5);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS, 1.5F, 0.5F);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private void tempestStrike(ServerLevel level, ServerPlayer owner) {
        Vec3 cloud = this.position();
        Vec3 ground = cloud.add(getOffset());
        if (!level.hasChunkAt(BlockPos.containing(ground))
                || !SingularityTargeting.isAreaLoaded(level, cloud, TEMPEST_RADIUS)) {
            return;
        }
        AABB box = new AABB(ground.x - TEMPEST_RADIUS, ground.y - 3.0, ground.z - TEMPEST_RADIUS,
                ground.x + TEMPEST_RADIUS, cloud.y, ground.z + TEMPEST_RADIUS);
        List<Mob> mobs = level.getEntitiesOfClass(Mob.class, box, mob -> StormcallerTargeting.isHostile(mob)
                && SingularityTargeting.hasLineOfSight(level, this, cloud, SingularityTargeting.centerOf(mob)));
        if (mobs.isEmpty()) {
            return;
        }
        Mob target = mobs.get(this.random.nextInt(mobs.size()));
        StormArcEntity arc = ModEntities.STORM_ARC.create(level);
        if (arc == null) {
            return;
        }
        Vec3 start = cloud.add(this.random.nextDouble() * 3.0 - 1.5, 0.0, this.random.nextDouble() * 3.0 - 1.5);
        arc.makeSingleStrike();
        arc.launch(owner.getUUID(), target.getUUID(), start, SingularityTargeting.centerOf(target), 0, new HashSet<>());
        level.addFreshEntity(arc);
    }

    private void sunburstDamage(ServerLevel level, ServerPlayer owner) {
        DamageSource damage = DawnArcDamage.create(level, this, owner);
        float amount = (4.0F + getRadius() * 3.0F) * UpgradeEffects.damageMultiplier(owner, ModItems.ARC_OF_THE_DAWN);
        for (Mob mob : mobsAround(level, getRadius(), DawnArcTargeting::isHostile)) {
            if (!SingularityTargeting.hasLineOfSight(level, this, this.position(), SingularityTargeting.centerOf(mob))) {
                continue;
            }
            mob.hurt(damage, amount);
            mob.igniteForSeconds(4.0F);
        }
        level.sendParticles(ParticleTypes.FLAME, getX(), getY(), getZ(), 60, 0.2, 0.2, 0.2, 0.25);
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

    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(getRadius() + getOffset().length() + 6.0);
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
