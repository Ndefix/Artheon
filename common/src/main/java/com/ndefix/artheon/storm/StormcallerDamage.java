package com.ndefix.artheon.storm;

import com.ndefix.artheon.Constants;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

public final class StormcallerDamage {

    public static final ResourceKey<DamageType> TYPE =
            ResourceKey.create(Registries.DAMAGE_TYPE, Constants.id("stormcaller_lightning"));

    private StormcallerDamage() {
    }

    /** The owner is the credited attacker, so loot and XP of killed mobs behave like a player kill. */
    public static DamageSource create(ServerLevel level, Entity direct, ServerPlayer owner) {
        Holder<DamageType> holder = level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(TYPE);
        return new DamageSource(holder, direct, owner);
    }

    /** Share of the base damage dealt by the given jump (0 = the aimed target). Also used for the bolt thickness. */
    public static float falloff(int hop) {
        return (float) Math.pow(StormcallerStats.DAMAGE_FALLOFF, hop);
    }

    public static float amount(int hop) {
        return StormcallerStats.BASE_DAMAGE * falloff(hop);
    }
}
