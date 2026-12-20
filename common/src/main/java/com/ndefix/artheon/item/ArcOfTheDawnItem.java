package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.artifact.ArtifactTooltip;
import com.ndefix.artheon.artifact.HoldActivatable;
import com.ndefix.artheon.artifact.TooltipIcon;
import com.ndefix.artheon.dawn.DawnArcStats;
import com.ndefix.artheon.dawn.DawnBowEntity;
import com.ndefix.artheon.dawn.DawnBowSpawner;
import com.ndefix.artheon.teleport.AnchorEffects;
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

/**
 * Arc of the Dawn. Works only from the artifact slot: hold the activation key to draw the bow, release it to loose
 * an arrow of light. The longer the hold, the bigger and stronger the arrow.
 */
public class ArcOfTheDawnItem extends Item implements HoldActivatable {

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".arc_of_the_dawn.";
    private static final ChatFormatting ACCENT = ChatFormatting.YELLOW;

    public ArcOfTheDawnItem(Properties properties) {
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

    /** Key down: the bow appears and starts charging. */
    @Override
    public boolean activateFromSlot(ServerLevel level, ServerPlayer player, ItemStack stack) {
        long now = level.getGameTime();

        int remaining = ArtifactCooldown.remaining(stack, now, DawnArcStats.COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
            return true;
        }

        DawnBowSpawner.Result result = DawnBowSpawner.trySpawn(level, player);
        if (!result.isSuccess()) {
            deny(level, player, Component.translatable(result.translationKey()));
        }
        // The cooldown starts when the arrow is loosed (releaseFromSlot), not when the bow is drawn.
        return true;
    }

    /** Key up: loose the arrow, or fizzle when the hold was too short or interrupted. */
    @Override
    public void releaseFromSlot(ServerLevel level, ServerPlayer player, ItemStack stack, boolean cancelled) {
        DawnBowEntity bow = DawnBowSpawner.findDrawing(level, player);
        if (bow != null && bow.release(cancelled)) {
            ArtifactCooldown.start(player, this, stack, level.getGameTime(), DawnArcStats.COOLDOWN_TICKS);
        }
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    @Override
    public int cooldownTicks() {
        return DawnArcStats.COOLDOWN_TICKS;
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
        ArtifactTooltip.description(tooltip, "arc_of_the_dawn.description");
        ArtifactTooltip.effect(tooltip, ACCENT, "arc_of_the_dawn.effect.1", "arc_of_the_dawn.effect.2");

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DAMAGE, "stat.damage", Component.literal(
                Math.round(DawnArcStats.MIN_DAMAGE) + "-" + Math.round(DawnArcStats.MAX_DAMAGE)));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DURATION, "stat.charge",
                ArtifactTooltip.seconds(DawnArcStats.MAX_CHARGE_TICKS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.RANGE, "stat.range", ArtifactTooltip.blocks(DawnArcStats.MAX_RANGE));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.COUNT, "stat.pierce",
                Component.literal(Integer.toString(DawnArcStats.MAX_PIERCE)));
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, stack, DawnArcStats.COOLDOWN_TICKS);

        ArtifactTooltip.upgrades(tooltip, ACCENT, stack);
        ArtifactTooltip.recharging(tooltip, stack, DawnArcStats.COOLDOWN_TICKS);
    }
}