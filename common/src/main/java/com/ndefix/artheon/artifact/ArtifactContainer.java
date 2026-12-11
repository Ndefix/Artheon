package com.ndefix.artheon.artifact;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

/** Per-player storage for artifact slots, with NBT (de)serialization. */
public class ArtifactContainer extends SimpleContainer {

    private static final String SLOT_KEY = "Slot";

    public ArtifactContainer(int size) {
        super(size);
    }

    @Override
    public int getMaxStackSize() {
        return 1;
    }

    public ListTag createTag(HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack stack = getItem(i);
            if (!stack.isEmpty()) {
                CompoundTag entry = new CompoundTag();
                entry.putByte(SLOT_KEY, (byte) i);
                list.add(stack.save(registries, entry));
            }
        }
        return list;
    }

    public void fromTag(ListTag tag, HolderLookup.Provider registries) {
        for (int i = 0; i < getContainerSize(); i++) {
            setItem(i, ItemStack.EMPTY);
        }
        for (int i = 0; i < tag.size(); i++) {
            CompoundTag entry = tag.getCompound(i);
            int slot = entry.getByte(SLOT_KEY) & 255;
            if (slot < getContainerSize()) {
                ItemStack.parse(registries, entry).ifPresent(stack -> setItem(slot, stack));
            }
        }
    }

    /** Copies contents (not the container itself, so menu slots keep pointing at this instance). */
    public void copyFrom(ArtifactContainer other) {
        for (int i = 0; i < getContainerSize(); i++) {
            setItem(i, i < other.getContainerSize() ? other.getItem(i).copy() : ItemStack.EMPTY);
        }
    }
}