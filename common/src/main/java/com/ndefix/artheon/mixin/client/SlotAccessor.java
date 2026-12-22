package com.ndefix.artheon.mixin.client;

import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Allows moving a slot on screen; the position fields are final in vanilla. */
@Mixin(Slot.class)
public interface SlotAccessor {

    @Mutable
    @Accessor("x")
    void artheon$setX(int x);

    @Mutable
    @Accessor("y")
    void artheon$setY(int y);
}