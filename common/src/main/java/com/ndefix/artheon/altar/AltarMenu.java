package com.ndefix.artheon.altar;

import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.artifact.ArtifactSlot;
import com.ndefix.artheon.artifact.SlotActivatable;
import com.ndefix.artheon.component.ArtifactUpgrades;
import com.ndefix.artheon.registry.ModBlocks;
import com.ndefix.artheon.registry.ModDataComponents;
import com.ndefix.artheon.registry.ModMenus;
import com.ndefix.artheon.teleport.AnchorEffects;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.StardustHolder;
import com.ndefix.artheon.upgrade.UpgradeBranch;
import com.ndefix.artheon.upgrade.UpgradeTrees;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Menu of the Ascension Altar. The artifact lives in a temporary one-slot container that is handed back
 * when the menu closes (same approach as the enchanting table), so the altar needs no block entity.
 * All actions arrive as menu button ids (vanilla packet) and are validated here, on the server.
 */
public class AltarMenu extends AbstractContainerMenu {

    public static final int BUTTON_EXCHANGE_ONE = 0;
    public static final int BUTTON_EXCHANGE_BULK = 1;
    public static final int BUTTON_ASCEND = 50;
    /** Button id of branch i is BUTTON_BUY_BASE + i. */
    public static final int BUTTON_BUY_BASE = 100;

    private static final int ARTIFACT_SLOT = 0;
    private static final int FIRST_PLAYER_SLOT = 1;

    private final Container artifactContainer = new SimpleContainer(1);
    private final ContainerLevelAccess access;
    private final Player player;
    private final DataSlot stardust = DataSlot.standalone();

    /** Client constructor (the factory of the MenuType). */
    public AltarMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public AltarMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenus.altar(), containerId);
        this.access = access;
        this.player = inventory.player;

        this.addSlot(new ArtifactSlot(artifactContainer, 0, AltarLayout.ARTIFACT_X, AltarLayout.ARTIFACT_Y));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(inventory, col + row * 9 + 9,
                        AltarLayout.INV_X + col * 18, AltarLayout.INV_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(inventory, col, AltarLayout.INV_X + col * 18, AltarLayout.HOTBAR_Y));
        }

        this.addDataSlot(stardust);
        syncStardust();
    }

    /** Client: the balance last received from the server. */
    public int getStardust() {
        return stardust.get();
    }

    public ItemStack getArtifact() {
        return this.slots.get(ARTIFACT_SLOT).getItem();
    }

    @Override
    public void broadcastChanges() {
        syncStardust();
        super.broadcastChanges();
    }

    private void syncStardust() {
        if (!player.level().isClientSide) {
            stardust.set(StardustHolder.of(player).artheon$getStardust());
        }
    }

    @Override
    public boolean clickMenuButton(Player clicker, int id) {
        if (!(clicker instanceof ServerPlayer serverPlayer)) {
            return false;
        }
        if (id == BUTTON_EXCHANGE_ONE) {
            return exchange(serverPlayer, 1);
        }
        if (id == BUTTON_EXCHANGE_BULK) {
            return exchange(serverPlayer, AltarStats.BULK_STARDUST);
        }
        if (id == BUTTON_ASCEND) {
            return ascend(serverPlayer);
        }
        if (id >= BUTTON_BUY_BASE) {
            return buy(serverPlayer, id - BUTTON_BUY_BASE);
        }
        return false;
    }

    private boolean exchange(ServerPlayer serverPlayer, int requested) {
        StardustHolder holder = StardustHolder.of(serverPlayer);
        int room = AltarStats.MAX_STARDUST - holder.artheon$getStardust();
        int affordable = serverPlayer.experienceLevel / AltarStats.LEVELS_PER_STARDUST;
        int amount = Math.min(requested, Math.min(room, affordable));
        if (amount <= 0) {
            deny(serverPlayer);
            return false;
        }

        serverPlayer.giveExperienceLevels(-amount * AltarStats.LEVELS_PER_STARDUST);
        holder.artheon$setStardust(holder.artheon$getStardust() + amount);
        serverPlayer.serverLevel().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 1.0F, 1.2F);
        return true;
    }

    private boolean buy(ServerPlayer serverPlayer, int branchIndex) {
        ItemStack stack = artifactContainer.getItem(ARTIFACT_SLOT);
        if (stack.isEmpty()) {
            return false;
        }
        List<UpgradeBranch> branches = UpgradeTrees.branchesOf(stack.getItem());
        if (branchIndex < 0 || branchIndex >= branches.size()) {
            return false;
        }

        UpgradeBranch branch = branches.get(branchIndex);
        ArtifactUpgrades upgrades = stack.getOrDefault(ModDataComponents.ARTIFACT_UPGRADES, ArtifactUpgrades.EMPTY);
        int level = Math.min(upgrades.level(branch.id()), branch.maxLevel());
        if (level >= branch.maxLevel()) {
            return false;
        }

        StardustHolder holder = StardustHolder.of(serverPlayer);
        int cost = branch.costOf(level + 1);
        if (holder.artheon$getStardust() < cost) {
            deny(serverPlayer);
            return false;
        }

        // Measured with the OLD upgrades: a shorter cooldown must not leave a longer one running.
        long now = serverPlayer.level().getGameTime();
        int baseCooldown = stack.getItem() instanceof SlotActivatable activatable ? activatable.cooldownTicks() : 0;
        int runningBefore = ArtifactCooldown.remaining(stack, now, baseCooldown);

        holder.artheon$setStardust(holder.artheon$getStardust() - cost);
        stack.set(ModDataComponents.ARTIFACT_UPGRADES, upgrades.with(branch.id(), level + 1));
        if (runningBefore > 0) {
            ArtifactCooldown.capRunning(serverPlayer, stack.getItem(), stack, now, runningBefore, baseCooldown);
        }
        artifactContainer.setChanged();

        ServerLevel serverLevel = serverPlayer.serverLevel();
        serverLevel.playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.0F, 1.5F);
        access.execute((world, pos) -> {
            if (world instanceof ServerLevel altarLevel) {
                altarLevel.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5,
                        14, 0.25, 0.2, 0.25, 0.04);
            }
        });
        return true;
    }

    private boolean ascend(ServerPlayer serverPlayer) {
        ItemStack stack = artifactContainer.getItem(ARTIFACT_SLOT);
        if (stack.isEmpty() || !Ascension.isReady(stack)) {
            return false;
        }
        StardustHolder holder = StardustHolder.of(serverPlayer);
        if (holder.artheon$getStardust() < Ascension.COST) {
            deny(serverPlayer);
            return false;
        }

        holder.artheon$setStardust(holder.artheon$getStardust() - Ascension.COST);
        ArtifactUpgrades upgrades = stack.getOrDefault(ModDataComponents.ARTIFACT_UPGRADES, ArtifactUpgrades.EMPTY);
        stack.set(ModDataComponents.ARTIFACT_UPGRADES, upgrades.with(Ascension.BRANCH_ID, 1));
        artifactContainer.setChanged();

        serverPlayer.serverLevel().playSound(null, serverPlayer.getX(), serverPlayer.getY(), serverPlayer.getZ(),
                SoundEvents.BEACON_ACTIVATE, SoundSource.BLOCKS, 1.2F, 1.6F);
        access.execute((world, pos) -> {
            if (world instanceof ServerLevel altarLevel) {
                AscensionEffectEntity.spawn(altarLevel, AscensionEffectType.ASCEND,
                        pos.getCenter().add(0.0, 0.5, 0.0), net.minecraft.world.phys.Vec3.ZERO, 3.0F, 60, null);
                altarLevel.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5,
                        60, 0.3, 0.5, 0.3, 0.15);
            }
        });
        return true;
    }

    private static void deny(ServerPlayer serverPlayer) {
        AnchorEffects.playDenied(serverPlayer.serverLevel(), serverPlayer.position());
    }

    @Override
    public ItemStack quickMoveStack(Player clicker, int index) {
        ItemStack result = ItemStack.EMPTY;
        Slot slot = this.slots.get(index);
        if (slot.hasItem()) {
            ItemStack stack = slot.getItem();
            result = stack.copy();
            if (index == ARTIFACT_SLOT) {
                if (!this.moveItemStackTo(stack, FIRST_PLAYER_SLOT, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (!this.moveItemStackTo(stack, ARTIFACT_SLOT, FIRST_PLAYER_SLOT, false)) {
                return ItemStack.EMPTY;
            }

            if (stack.isEmpty()) {
                slot.setByPlayer(ItemStack.EMPTY);
            } else {
                slot.setChanged();
            }
            if (stack.getCount() == result.getCount()) {
                return ItemStack.EMPTY;
            }
            slot.onTake(clicker, stack);
        }
        return result;
    }

    @Override
    public boolean stillValid(Player clicker) {
        return stillValid(this.access, clicker, ModBlocks.ASCENSION_ALTAR);
    }

    @Override
    public void removed(Player clicker) {
        super.removed(clicker);
        this.access.execute((level, pos) -> this.clearContainer(clicker, this.artifactContainer));
    }
}