package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.*;
import com.ndefix.artheon.client.ClientLevelAccess;
import com.ndefix.artheon.seal.BladeSealSpawner;
import com.ndefix.artheon.seal.BladeSealStats;
import com.ndefix.artheon.teleport.AnchorEffects;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import java.util.Optional;
import com.ndefix.artheon.artifact.ArtifactCooldown;

import java.util.List;

/** Seal of a Hundred Blades. Works only from the artifact slot, like every artifact of the mod. */
public class SealOfAHundredBladesItem extends Item implements SlotActivatable {

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".seal_of_a_hundred_blades.";
    private static final ChatFormatting ACCENT = ChatFormatting.GOLD;

    public SealOfAHundredBladesItem(Properties properties) {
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

        int remaining = ArtifactCooldown.remaining(stack, now, BladeSealStats.COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
            return true;
        }

        BladeSealSpawner.Result result = BladeSealSpawner.trySpawn(level, player);
        if (!result.isSuccess()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return true;
        }

        // Cooldown starts at activation and only after the seal was opened.
        ArtifactCooldown.start(player, this, stack, now, BladeSealStats.COOLDOWN_TICKS);
        return true;
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    @Override
    public int cooldownTicks() {
        return BladeSealStats.COOLDOWN_TICKS;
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
        ArtifactTooltip.description(tooltip, "seal_of_a_hundred_blades.description");
        ArtifactTooltip.effect(tooltip, ACCENT, "seal_of_a_hundred_blades.effect.1", "seal_of_a_hundred_blades.effect.2");

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.RADIUS, "stat.radius", ArtifactTooltip.blocks(BladeSealStats.RADIUS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DURATION, "stat.duration", ArtifactTooltip.seconds(BladeSealStats.ACTIVE_TICKS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.COUNT, "stat.blades", Component.literal(Integer.toString(BladeSealStats.MAX_BLADES)));
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, stack, BladeSealStats.COOLDOWN_TICKS);

        ArtifactTooltip.upgrades(tooltip, ACCENT, stack);
        ArtifactTooltip.recharging(tooltip, stack, BladeSealStats.COOLDOWN_TICKS);
    }
}