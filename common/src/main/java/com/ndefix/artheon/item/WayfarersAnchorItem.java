package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.artifact.ArtifactTooltip;
import com.ndefix.artheon.artifact.SlotActivatable;
import com.ndefix.artheon.client.ClientLevelAccess;
import com.ndefix.artheon.component.AnchorLocation;
import com.ndefix.artheon.registry.ModDataComponents;
import com.ndefix.artheon.teleport.AnchorEffects;
import com.ndefix.artheon.teleport.AnchorSafety;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import java.util.Optional;

import java.util.List;
import java.util.Locale;

/**
 * Wayfarer's Anchor. Works only from the artifact slot: press the activation key to save a position,
 * press it again to return to it. All state changes happen on the server.
 */
public class WayfarersAnchorItem extends Item implements SlotActivatable {

    public static final int COOLDOWN_TICKS = 120 * 20;

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".wayfarers_anchor.";
    private static final String TOOLTIP = "tooltip." + Constants.MOD_ID + ".wayfarers_anchor.";
    private static final ChatFormatting ACCENT = ChatFormatting.AQUA;

    public WayfarersAnchorItem(Properties properties) {
        super(properties);
    }

    /** Using the item from a hand does nothing except explain how to use it. */
    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            serverPlayer.displayClientMessage(Component.translatable(MESSAGE + "use_slot_hint",
                    Component.keybind(ArtifactActivation.KEY_TRANSLATION)).withStyle(ChatFormatting.YELLOW), true);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public boolean activateFromSlot(ServerLevel level, ServerPlayer player, ItemStack stack) {
        long now = level.getGameTime();

        int remaining = getRemainingCooldownTicks(stack, now);
        if (remaining > 0) {
            // The vanilla overlay is lost on relog; restore it from the persistent value.
            player.getCooldowns().addCooldown(this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", formatDuration(remaining)));
            return true;
        }

        AnchorLocation saved = stack.get(ModDataComponents.ANCHOR_LOCATION);
        if (saved == null) {
            savePosition(level, player, stack);
        } else if (player.isShiftKeyDown()) {
            clearPosition(level, player, stack);
        } else {
            teleportToSaved(level, player, stack, saved, now);
        }
        return true;
    }

    private void savePosition(ServerLevel level, ServerPlayer player, ItemStack stack) {
        if (player.isPassenger()) {
            deny(level, player, Component.translatable(MESSAGE + "riding"));
            return;
        }

        Vec3 position = player.position();
        AnchorSafety.Result result = AnchorSafety.check(level, player, position);
        if (!result.isSafe()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return;
        }

        stack.set(ModDataComponents.ANCHOR_LOCATION,
                new AnchorLocation(level.dimension(), position.x, position.y, position.z));
        AnchorEffects.playSaved(level, position);
        player.displayClientMessage(Component.translatable(MESSAGE + "saved",
                        Mth.floor(position.x), Mth.floor(position.y), Mth.floor(position.z))
                .withStyle(ChatFormatting.AQUA), true);
    }

    private void clearPosition(ServerLevel level, ServerPlayer player, ItemStack stack) {
        stack.remove(ModDataComponents.ANCHOR_LOCATION);
        AnchorEffects.playCleared(level, player.position());
        player.displayClientMessage(Component.translatable(MESSAGE + "cleared").withStyle(ChatFormatting.GRAY), true);
    }

    private void teleportToSaved(ServerLevel level, ServerPlayer player, ItemStack stack, AnchorLocation saved, long now) {
        if (!saved.dimension().equals(level.dimension())) {
            deny(level, player, Component.translatable(MESSAGE + "fail.wrong_dimension", dimensionName(saved.dimension())));
            return;
        }
        if (player.isPassenger()) {
            deny(level, player, Component.translatable(MESSAGE + "riding"));
            return;
        }

        Vec3 target = saved.position();
        AnchorSafety.Result result = AnchorSafety.check(level, player, target);
        if (!result.isSafe()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return;
        }

        AnchorEffects.playDeparture(level, player.position());
        player.connection.teleport(target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
        AnchorEffects.playArrival(level, target);

        // Cooldown is applied only after a successful teleport.
        stack.remove(ModDataComponents.ANCHOR_LOCATION);
        stack.set(ModDataComponents.READY_AT_TICK, now + COOLDOWN_TICKS);
        player.getCooldowns().addCooldown(this, COOLDOWN_TICKS);
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    /** Remaining cooldown in ticks, 0 if ready. Values further in the future than one full cooldown are treated as stale. */
    public static int getRemainingCooldownTicks(ItemStack stack, long now) {
        Long readyAt = stack.get(ModDataComponents.READY_AT_TICK);
        if (readyAt == null) {
            return 0;
        }
        long remaining = readyAt - now;
        if (remaining <= 0 || remaining > COOLDOWN_TICKS) {
            return 0;
        }
        return (int) remaining;
    }

    private static String formatDuration(int ticks) {
        int seconds = (ticks + 19) / 20;
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    private static Component dimensionName(ResourceKey<Level> dimension) {
        ResourceLocation id = dimension.location();
        return Component.translatableWithFallback(
                Constants.MOD_ID + ".dimension." + id.getNamespace() + "." + id.getPath(), id.toString());
    }

    @Override
    public int cooldownTicks() {
        return COOLDOWN_TICKS;
    }

    @Override
    public ChatFormatting accent() {
        return ACCENT;
    }

    @Override
    public Optional<TooltipComponent> getTooltipImage(ItemStack stack) {
        return ArtifactTooltip.banner(ACCENT);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.has(ModDataComponents.ANCHOR_LOCATION) || super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        ArtifactTooltip.header(tooltip);
        ArtifactTooltip.description(tooltip, "wayfarers_anchor.description.1", "wayfarers_anchor.description.2");

        ArtifactTooltip.blank(tooltip);
        AnchorLocation saved = stack.get(ModDataComponents.ANCHOR_LOCATION);
        if (saved == null) {
            tooltip.add(Component.translatable(TOOLTIP + "empty").withStyle(ChatFormatting.DARK_GRAY));
        } else {
            tooltip.add(Component.translatable(TOOLTIP + "saved").withStyle(ACCENT));
            ArtifactTooltip.stat(tooltip, ACCENT, "LOCATION", Component.literal(
                    Mth.floor(saved.x()) + ", " + Mth.floor(saved.y()) + ", " + Mth.floor(saved.z())));
            ArtifactTooltip.stat(tooltip, ACCENT, "LOCATION", dimensionName(saved.dimension()));
            tooltip.add(Component.translatable(TOOLTIP + "sneak_hint", ArtifactTooltip.activationKey())
                    .withStyle(ChatFormatting.DARK_GRAY));
        }

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, COOLDOWN_TICKS);

        ArtifactTooltip.recharging(tooltip, stack, COOLDOWN_TICKS);
    }
}