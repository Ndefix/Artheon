package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.*;
import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.teleport.AnchorEffects;
import com.ndefix.artheon.vein.VeinPulse;
import com.ndefix.artheon.vein.VeinStats;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/** Veinseeker's Eye. Works only from the artifact slot, like every artifact of the mod. */
public class VeinseekersEyeItem extends Item implements SlotActivatable {

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".veinseekers_eye.";
    private static final ChatFormatting ACCENT = ChatFormatting.GREEN;

    public VeinseekersEyeItem(Properties properties) {
        super(properties);
    }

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

        int remaining = ArtifactCooldown.remaining(stack, now, VeinStats.COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
            return true;
        }

        VeinPulse.Outcome outcome = VeinPulse.cast(level, player);
        if (!outcome.result().isSuccess()) {
            deny(level, player, Component.translatable(outcome.result().translationKey()));
            return true;
        }

        // The cooldown also applies to an empty pulse: it protects the server from scan spam.
        ArtifactCooldown.start(player, this, stack, now, VeinStats.COOLDOWN_TICKS);

        MutableComponent feedback = outcome.found() > 0
                ? Component.translatable(MESSAGE + "found", outcome.found()).withStyle(ACCENT)
                : Component.translatable(MESSAGE + "none").withStyle(ChatFormatting.GRAY);
        player.displayClientMessage(feedback, true);
        return true;
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    @Override
    public int cooldownTicks() {
        return VeinStats.COOLDOWN_TICKS;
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
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);

        ArtifactTooltip.header(tooltip);
        ArtifactTooltip.description(tooltip, "veinseekers_eye.description");
        ArtifactTooltip.effect(tooltip, ACCENT, "veinseekers_eye.effect.1", "veinseekers_eye.effect.2");

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.RADIUS, "stat.radius", ArtifactTooltip.blocks(VeinStats.RADIUS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DURATION, "stat.duration",
                ArtifactTooltip.seconds(VeinStats.HIGHLIGHT_TICKS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.COUNT, "stat.max_ores",
                Component.literal(Integer.toString(VeinStats.MAX_ORES)));
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, stack, VeinStats.COOLDOWN_TICKS);

        ArtifactTooltip.upgrades(tooltip, ACCENT, stack);
        ArtifactTooltip.recharging(tooltip, stack, VeinStats.COOLDOWN_TICKS);
    }
}
