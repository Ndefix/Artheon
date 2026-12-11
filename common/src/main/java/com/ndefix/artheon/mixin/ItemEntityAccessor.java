package com.ndefix.artheon.mixin;

import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.UUID;

/** Vanilla keeps these three fields private without getters; needed to avoid taking other players' items. */
@Mixin(ItemEntity.class)
public interface ItemEntityAccessor {

    @Accessor("target")
    UUID artheon$getTarget();

    @Accessor("thrower")
    UUID artheon$getThrower();

    @Accessor("pickupDelay")
    int artheon$getPickupDelay();
}