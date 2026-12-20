package com.ndefix.artheon.mixin;

import com.ndefix.artheon.artifact.ArtifactContainer;
import com.ndefix.artheon.artifact.ArtifactHolder;
import com.ndefix.artheon.artifact.ArtifactSlotLayout;
import com.ndefix.artheon.altar.AltarStats;
import com.ndefix.artheon.upgrade.StardustHolder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class MixinPlayer implements ArtifactHolder, StardustHolder {

    // Created lazily on purpose: InventoryMenu is constructed inside Player's constructor,
    // so we must not rely on field initializer ordering.
    @Unique
    private ArtifactContainer artheon$artifactContainer;

    @Unique
    private int artheon$stardust;

    @Override
    public ArtifactContainer artheon$getArtifactContainer() {
        if (this.artheon$artifactContainer == null) {
            this.artheon$artifactContainer = new ArtifactContainer(ArtifactSlotLayout.SLOT_COUNT);
        }
        return this.artheon$artifactContainer;
    }

    @Override
    public int artheon$getStardust() {
        return this.artheon$stardust;
    }

    @Override
    public void artheon$setStardust(int amount) {
        this.artheon$stardust = Math.max(0, Math.min(amount, AltarStats.MAX_STARDUST));
    }

    @Inject(method = "addAdditionalSaveData", at = @At("TAIL"))
    private void artheon$saveArtifacts(CompoundTag compound, CallbackInfo ci) {
        Player self = (Player) (Object) this;
        compound.put(ArtifactSlotLayout.NBT_KEY, this.artheon$getArtifactContainer().createTag(self.registryAccess()));
        compound.putInt(StardustHolder.NBT_KEY, this.artheon$stardust);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("TAIL"))
    private void artheon$loadArtifacts(CompoundTag compound, CallbackInfo ci) {
        if (compound.contains(ArtifactSlotLayout.NBT_KEY, Tag.TAG_LIST)) {
            Player self = (Player) (Object) this;
            this.artheon$getArtifactContainer().fromTag(
                    compound.getList(ArtifactSlotLayout.NBT_KEY, Tag.TAG_COMPOUND), self.registryAccess());
        }
        if (compound.contains(StardustHolder.NBT_KEY, Tag.TAG_INT)) {
            this.artheon$setStardust(compound.getInt(StardustHolder.NBT_KEY));
        }
    }

    @Inject(method = "dropEquipment", at = @At("TAIL"))
    private void artheon$dropArtifacts(CallbackInfo ci) {
        Player self = (Player) (Object) this;
        if (self.level().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
            return;
        }
        ArtifactContainer container = this.artheon$getArtifactContainer();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            container.setItem(i, ItemStack.EMPTY);
            // Same rule vanilla applies to the inventory: curse of vanishing destroys the item.
            if (!EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                self.drop(stack, true, false);
            }
        }
    }
}