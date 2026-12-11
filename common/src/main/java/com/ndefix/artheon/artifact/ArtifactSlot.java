package com.ndefix.artheon.artifact;

import com.ndefix.artheon.tag.ModTags;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Accepts only items from the artheon:artifacts tag. Validated on both sides, enforced by the server. */
public class ArtifactSlot extends Slot {

    public ArtifactSlot(Container container, int slot, int x, int y) {
        super(container, slot, x, y);
    }

    @Override
    public boolean mayPlace(ItemStack stack) {
        return stack.is(ModTags.ARTIFACTS);
    }
}