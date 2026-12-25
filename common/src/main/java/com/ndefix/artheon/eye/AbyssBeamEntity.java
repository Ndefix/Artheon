package com.ndefix.artheon.eye;

import com.ndefix.artheon.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Purely visual gaze beam. The damage is dealt by the eye; this entity only lets clients draw it. Not saved. */
public class AbyssBeamEntity extends Entity {

    private static final EntityDataAccessor<Vector3f> DATA_OFFSET =
            SynchedEntityData.defineId(AbyssBeamEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<Integer> DATA_SOURCE =
            SynchedEntityData.defineId(AbyssBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_INDEX =
            SynchedEntityData.defineId(AbyssBeamEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_FINALE =
            SynchedEntityData.defineId(AbyssBeamEntity.class, EntityDataSerializers.BOOLEAN);

    public AbyssBeamEntity(EntityType<? extends AbyssBeamEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    /** sourceIndex: 0 = the big eye, 1 and 2 = the lesser eyes. */
    public static void spawn(ServerLevel level, Entity eye, Vec3 start, Vec3 end, int sourceIndex, boolean finale) {
        AbyssBeamEntity beam = ModEntities.ABYSS_BEAM.create(level);
        if (beam == null) {
            return;
        }
        beam.moveTo(start.x, start.y, start.z, 0.0F, 0.0F);
        beam.entityData.set(DATA_OFFSET,
                new Vector3f((float) (end.x - start.x), (float) (end.y - start.y), (float) (end.z - start.z)));
        beam.entityData.set(DATA_SOURCE, eye.getId());
        beam.entityData.set(DATA_INDEX, sourceIndex);
        beam.entityData.set(DATA_FINALE, finale);
        level.addFreshEntity(beam);
    }

    public Vec3 getOffset() {
        Vector3f offset = this.entityData.get(DATA_OFFSET);
        return new Vec3(offset.x(), offset.y(), offset.z());
    }

    public int getSourceId() {
        return this.entityData.get(DATA_SOURCE);
    }

    public int getSourceIndex() {
        return this.entityData.get(DATA_INDEX);
    }

    public boolean isFinale() {
        return this.entityData.get(DATA_FINALE);
    }

    public int getLifetime() {
        return isFinale() ? AbyssEyeStats.FINALE_BEAM_LIFETIME : AbyssEyeStats.BEAM_LIFETIME;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_OFFSET, new Vector3f());
        builder.define(DATA_SOURCE, -1);
        builder.define(DATA_INDEX, 0);
        builder.define(DATA_FINALE, false);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && this.tickCount >= getLifetime()) {
            this.discard();
        }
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
        Vec3 start = this.position();
        return new AABB(start, start.add(getOffset())).inflate(4.0);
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
