package com.ndefix.artheon.dawn;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;

import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The arrow of light. It flies straight at a constant speed; both sides run the same movement (the velocity is
 * synchronized by vanilla tracking), and only the server decides hits. The only synchronized value of its own is
 * the power (0..1), which the renderer turns into size. The entity position is the center of the bolt. Not saved.
 */
public class DawnArrowEntity extends Entity {

    private static final EntityDataAccessor<Float> DATA_POWER =
            SynchedEntityData.defineId(DawnArrowEntity.class, EntityDataSerializers.FLOAT);

    private static final double RENDER_DISTANCE_SQR = 128.0 * 128.0;
    /** Client only: a ghost arrow whose removal packet never came disappears by itself. */
    private static final int MAX_CLIENT_AGE = 120;

    // Server only.
    private UUID ownerId;
    private int lifetime;
    private int pierceLeft;
    private boolean sunburst;
    private final Set<Integer> hitMobs = new HashSet<>();

    public DawnArrowEntity(EntityType<? extends DawnArrowEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    /** Call after the position is set and before the entity is added to the level. */
    public void launch(UUID ownerId, Vec3 direction, float power) {
        this.ownerId = ownerId;
        this.entityData.set(DATA_POWER, power);
        this.pierceLeft = DawnArcStats.pierce(power);
        this.lifetime = DawnArcStats.lifetimeTicks(power);
        this.setDeltaMovement(direction.scale(DawnArcStats.speed(power)));
    }

    public void addPierce(int extra) {
        this.pierceLeft += extra;
    }

    public void enableSunburst() {
        this.sunburst = true;
    }

    private void burst(ServerLevel level, ServerPlayer owner, Vec3 pos) {
        if (this.sunburst) {
            AscensionEffectEntity.spawn(level, AscensionEffectType.SUNBURST, pos, Vec3.ZERO,
                    3.0F + 3.0F * getPower(), 30, owner);
            level.playSound(null, pos.x, pos.y, pos.z, net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE,
                    net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.3F);
        }
    }

    public float getPower() {
        return this.entityData.get(DATA_POWER);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_POWER, 0.0F);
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
        if (owner == null || --this.lifetime < 0) {
            if (owner != null) {
                burst(level, owner, this.position());
            }
            this.discard();
            return;
        }

        Vec3 from = this.position();
        Vec3 end = from.add(this.getDeltaMovement());
        if (!level.hasChunkAt(BlockPos.containing(end))) {
            // Never load chunks: the arrow ends at the edge of the loaded world.
            this.discard();
            return;
        }

        boolean blocked = false;
        BlockHitResult block = level.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, this));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
            blocked = true;
        }

        Vec3 stop = strikeMobs(level, owner, from, end);
        if (stop != null) {
            end = stop;
        }
        this.setPos(end.x, end.y, end.z);

        if (blocked || stop != null) {
            DawnArcEffects.impact(level, end, getPower());
            // Pulled back a little so the burst is not inside the block that was hit.
            burst(level, owner, end.subtract(this.getDeltaMovement().normalize().scale(0.3)));
            this.discard();
        }
    }

    private record Hit(Mob mob, Vec3 point, double distance) {
    }

    /**
     * Damages the hostile mobs the arrow passes through between the two points, nearest first, each mob once.
     *
     * @return where the arrow stops when its pierce count is used up, otherwise null
     */
    private Vec3 strikeMobs(ServerLevel level, ServerPlayer owner, Vec3 from, Vec3 to) {
        float power = getPower();
        double radius = DawnArcStats.radius(power);
        AABB search = new AABB(from, to).inflate(radius + 1.0);

        List<Hit> hits = new ArrayList<>();
        for (Mob mob : level.getEntitiesOfClass(Mob.class, search,
                candidate -> DawnArcTargeting.isHostile(candidate) && !hitMobs.contains(candidate.getId()))) {
            AABB box = mob.getBoundingBox().inflate(radius);
            // AABB#clip does not report a start point that is already inside the box.
            Optional<Vec3> entry = box.contains(from) ? Optional.of(from) : box.clip(from, to);
            entry.ifPresent(point -> hits.add(new Hit(mob, point, from.distanceToSqr(point))));
        }
        if (hits.isEmpty()) {
            return null;
        }
        hits.sort(Comparator.comparingDouble(Hit::distance));

        DamageSource source = DawnArcDamage.create(level, this, owner);
        float amount = DawnArcStats.damage(power) * UpgradeEffects.damageMultiplier(owner, ModItems.ARC_OF_THE_DAWN);
        Vec3 stop = null;
        for (Hit hit : hits) {
            if (pierceLeft <= 0) {
                break;
            }
            hitMobs.add(hit.mob().getId());
            hit.mob().hurt(source, amount);
            pierceLeft--;
            DawnArcEffects.hit(level, hit.point(), power);
            if (pierceLeft <= 0) {
                stop = hit.point();
            }
        }
        return stop;
    }

    private void clientTick() {
        if (this.tickCount > MAX_CLIENT_AGE) {
            this.discard();
            return;
        }
        Vec3 from = this.position();
        Vec3 motion = this.getDeltaMovement();
        this.setPos(from.x + motion.x, from.y + motion.y, from.z + motion.z);
        DawnArcEffects.trail(this.level(), from, this.position(), getPower(), this.random);
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null || !(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        return player.isAlive() ? player : null;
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

    /** The glow and the trail are much larger than the 0.5 hit box. */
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