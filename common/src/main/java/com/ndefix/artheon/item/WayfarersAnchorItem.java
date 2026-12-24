package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.*;
import com.ndefix.artheon.component.AnchorLocation;
import com.ndefix.artheon.registry.ModDataComponents;
import com.ndefix.artheon.teleport.AnchorEffects;
import com.ndefix.artheon.teleport.AnchorSafety;
import com.ndefix.artheon.ascension.AscensionEffectEntity;
import com.ndefix.artheon.ascension.AscensionEffectType;
import com.ndefix.artheon.upgrade.Ascension;
import com.ndefix.artheon.upgrade.UpgradeEffects;
import com.ndefix.artheon.upgrade.UpgradeStat;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import com.ndefix.artheon.artifact.ArtifactCooldown;

import java.util.List;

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

        if (returnThroughRift(level, player, stack, now)) {
            return true;
        }

        int remaining = ArtifactCooldown.remaining(stack, now, COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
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

        Vec3 departure = player.position();
        AnchorEffects.playDeparture(level, departure);
        player.connection.teleport(target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
        AnchorEffects.playArrival(level, target);

        // Cooldown is applied only after a successful teleport.
        stack.remove(ModDataComponents.ANCHOR_LOCATION);
        ArtifactCooldown.start(player, this, stack, now, COOLDOWN_TICKS);
        applyArrivalBuffs(player, stack);
        if (Ascension.isAscended(stack)) {
            openRift(level, player, stack, departure, target, now);
        }
    }

    /** How long the rift back to the departure point stays open. */
    private static final int RIFT_TICKS = 15 * 20;

    private static void applyArrivalBuffs(ServerPlayer player, ItemStack stack) {
        int ward = 20 * (int) UpgradeEffects.total(stack, UpgradeStat.WARD);
        if (ward > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, ward, 1));
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, ward, 0));
        }
        int speed = 20 * (int) UpgradeEffects.total(stack, UpgradeStat.SPEED);
        if (speed > 0) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, speed, 1));
            player.addEffect(new MobEffectInstance(MobEffects.JUMP, speed, 1));
        }
    }

    private void openRift(ServerLevel level, ServerPlayer player, ItemStack stack, Vec3 departure, Vec3 arrival,
                          long now) {
        stack.set(ModDataComponents.RIFT_ECHO,
                new AnchorLocation(level.dimension(), departure.x, departure.y, departure.z));
        stack.set(ModDataComponents.RIFT_ECHO_UNTIL, now + RIFT_TICKS);
        AscensionEffectEntity.spawn(level, AscensionEffectType.RIFT_ECHO, departure, Vec3.ZERO, 1.2F,
                RIFT_TICKS, player);
        AscensionEffectEntity.spawn(level, AscensionEffectType.RIFT_BURST, arrival.add(0.0, 1.0, 0.0), Vec3.ZERO,
                4.0F, 24, player);
    }

    /** Ascended: while the rift is open, the key returns the player to the departure point, even on cooldown. */
    private boolean returnThroughRift(ServerLevel level, ServerPlayer player, ItemStack stack, long now) {
        AnchorLocation echo = stack.get(ModDataComponents.RIFT_ECHO);
        if (echo == null) {
            return false;
        }
        Long until = stack.get(ModDataComponents.RIFT_ECHO_UNTIL);
        if (until == null || now > until || until - now > RIFT_TICKS) {
            stack.remove(ModDataComponents.RIFT_ECHO);
            stack.remove(ModDataComponents.RIFT_ECHO_UNTIL);
            return false;
        }
        if (!echo.dimension().equals(level.dimension())) {
            deny(level, player, Component.translatable(MESSAGE + "fail.wrong_dimension",
                    dimensionName(echo.dimension())));
            return true;
        }
        if (player.isPassenger()) {
            deny(level, player, Component.translatable(MESSAGE + "riding"));
            return true;
        }
        Vec3 target = echo.position();
        AnchorSafety.Result result = AnchorSafety.check(level, player, target);
        if (!result.isSafe()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return true;
        }
        AnchorEffects.playDeparture(level, player.position());
        player.connection.teleport(target.x, target.y, target.z, player.getYRot(), player.getXRot());
        player.fallDistance = 0.0F;
        AnchorEffects.playArrival(level, target);
        stack.remove(ModDataComponents.RIFT_ECHO);
        stack.remove(ModDataComponents.RIFT_ECHO_UNTIL);
        return true;
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    /** Remaining cooldown in ticks, 0 if ready. Values further in the future than one full cooldown are treated as stale. */

    public static int getRemainingCooldownTicks(ItemStack stack, long now) {
        return ArtifactCooldown.remaining(stack, now, COOLDOWN_TICKS);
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
            ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.LOCATION, "stat.position", Component.literal(
                    Mth.floor(saved.x()) + ", " + Mth.floor(saved.y()) + ", " + Mth.floor(saved.z())));
            ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.LOCATION, "stat.dimension", dimensionName(saved.dimension()));
        }

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, stack, COOLDOWN_TICKS);

        ArtifactTooltip.upgrades(tooltip, ACCENT, stack);
        ArtifactTooltip.recharging(tooltip, stack, COOLDOWN_TICKS);
    }
}