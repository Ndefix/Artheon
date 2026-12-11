package com.ndefix.artheon.mixin;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactContainer;
import com.ndefix.artheon.artifact.ArtifactHolder;
import com.ndefix.artheon.artifact.ArtifactSlot;
import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(InventoryMenu.class)
public abstract class MixinInventoryMenu extends AbstractContainerMenu {

    // Required by the compiler only; Mixin discards this constructor.
    protected MixinInventoryMenu(MenuType<?> menuType, int containerId) {
        super(menuType, containerId);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void artheon$addArtifactSlots(Inventory playerInventory, boolean active, Player owner, CallbackInfo ci) {
        ArtifactContainer container = ArtifactHolder.containerOf(owner);
        for (int i = 0; i < ArtifactSlotLayout.SLOT_COUNT; i++) {
            Slot slot = this.addSlot(new ArtifactSlot(container, i,
                    ArtifactSlotLayout.slotX(i), ArtifactSlotLayout.slotY(i)));
            if (slot.index != ArtifactSlotLayout.FIRST_MENU_INDEX + i) {
                Constants.LOG.warn("Artifact slot got menu index {} instead of {}; another mod probably added slots too.",
                        slot.index, ArtifactSlotLayout.FIRST_MENU_INDEX + i);
            }
        }
    }

    /** Shift-click: inventory/hotbar -> artifact slot, artifact slot -> inventory/hotbar. */
    @Inject(method = "quickMoveStack", at = @At("HEAD"), cancellable = true)
    private void artheon$quickMoveArtifacts(Player player, int index, CallbackInfoReturnable<ItemStack> cir) {
        int artifactEnd = ArtifactSlotLayout.FIRST_MENU_INDEX + ArtifactSlotLayout.SLOT_COUNT;
        boolean fromArtifact = index >= ArtifactSlotLayout.FIRST_MENU_INDEX && index < artifactEnd;
        boolean fromInventory = index >= ArtifactSlotLayout.PLAYER_INVENTORY_START
                && index < ArtifactSlotLayout.PLAYER_INVENTORY_END;
        if (!fromArtifact && !fromInventory) {
            return;
        }

        Slot source = this.slots.get(index);
        if (!source.hasItem()) {
            return;
        }
        ItemStack stack = source.getItem();
        ItemStack original = stack.copy();

        boolean moved = fromArtifact
                ? this.moveItemStackTo(stack, ArtifactSlotLayout.PLAYER_INVENTORY_START, ArtifactSlotLayout.PLAYER_INVENTORY_END, false)
                : this.moveItemStackTo(stack, ArtifactSlotLayout.FIRST_MENU_INDEX, artifactEnd, false);

        if (!moved) {
            if (fromArtifact) {
                cir.setReturnValue(ItemStack.EMPTY);
            }
            // From the inventory, fall through to vanilla behaviour (e.g. inventory <-> hotbar).
            return;
        }

        if (stack.isEmpty()) {
            source.setByPlayer(ItemStack.EMPTY);
        } else {
            source.setChanged();
        }
        source.onTake(player, stack);
        cir.setReturnValue(original);
    }
}