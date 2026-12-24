package com.ndefix.artheon.seal;

import com.ndefix.artheon.registry.ModItems;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * One spectral blade. It falls straight down at a constant speed; both sides run the same movement
 * (the velocity is synchronized by vanilla tracking), and only the server decides the impact.
 * The entity position is the blade tip. Not saved to disk.
 */
public class FallingBladeEntity extends Entity {

    private UUID ownerId;
    /** Server only. */
    private double impactY;
    /** Server only. */
    private int ticksLeft;

    public FallingBladeEntity(EntityType<? extends FallingBladeEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
        this.setInvulnerable(true);
    }

    /** Call after the position is set and before the entity is added to the level. */
    public void launch(UUID ownerId, double impactY, int fallTicks) {
        this.ownerId = ownerId;
        this.impactY = impactY;
        this.ticksLeft = fallTicks;
        this.setDeltaMovement(0.0, (impactY - this.getY()) / fallTicks, 0.0);
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);

        if (this.level() instanceof ServerLevel serverLevel && --this.ticksLeft <= 0) {
            this.setPos(this.getX(), this.impactY, this.getZ());
            impact(serverLevel);
            this.discard();
        }
    }

    private void impact(ServerLevel level) {
        ServerPlayer owner = resolveOwner(level);
        if (owner == null) {
            return;
        }

        double x = this.getX();
        double y = this.impactY;
        double z = this.getZ();

        DamageSource damage = BladeSealDamage.create(level, this, owner);
        float amount = BladeSealStats.BLADE_DAMAGE * UpgradeEffects.damageMultiplier(owner, ModItems.SEAL_OF_A_HUNDRED_BLADES);
        AABB box = new AABB(x - BladeSealStats.HIT_RADIUS, y - BladeSealStats.HIT_HALF_HEIGHT, z - BladeSealStats.HIT_RADIUS,
                x + BladeSealStats.HIT_RADIUS, y + BladeSealStats.HIT_HALF_HEIGHT, z + BladeSealStats.HIT_RADIUS);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, box, BladeSealTargeting::isHostile)) {
            mob.hurt(damage, amount);
            int slowTicks = 20 * (int) UpgradeEffects.total(
                    UpgradeEffects.equipped(owner, ModItems.SEAL_OF_A_HUNDRED_BLADES), UpgradeStat.SLOW);
            if (slowTicks > 0 && mob.isAlive()) {
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, slowTicks, 2), owner);
            }
        }

        level.sendParticles(ParticleTypes.CRIT, x, y, z, 6, 0.2, 0.3, 0.2, 0.25);
        level.sendParticles(ParticleTypes.END_ROD, x, y, z, 3, 0.15, 0.2, 0.15, 0.03);
        level.playSound(null, x, y, z, SoundEvents.TRIDENT_HIT_GROUND, SoundSource.PLAYERS,
                0.35F, 1.3F + this.random.nextFloat() * 0.4F);
    }

    private ServerPlayer resolveOwner(ServerLevel level) {
        if (ownerId == null || !(level.getEntity(ownerId) instanceof ServerPlayer player)) {
            return null;
        }
        return player.isAlive() ? player : null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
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

    /** The rendered blade is much taller than the 0.5 hit box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return this.getBoundingBox().inflate(1.0, 1.5, 1.0);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
    }
}