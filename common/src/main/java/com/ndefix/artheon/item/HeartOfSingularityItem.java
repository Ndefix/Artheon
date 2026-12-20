package com.ndefix.artheon.item;

import com.ndefix.artheon.Constants;
import com.ndefix.artheon.artifact.ArtifactActivation;
import com.ndefix.artheon.artifact.ArtifactCooldown;
import com.ndefix.artheon.artifact.ArtifactTooltip;
import com.ndefix.artheon.artifact.SlotActivatable;
import com.ndefix.artheon.singularity.SingularitySpawner;
import com.ndefix.artheon.singularity.SingularityStats;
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
import com.ndefix.artheon.artifact.TooltipIcon;

import java.util.List;

/** Heart of Singularity. Works only from the artifact slot, like every artifact of the mod. */
public class HeartOfSingularityItem extends Item implements SlotActivatable {

    private static final String MESSAGE = "message." + Constants.MOD_ID + ".heart_of_singularity.";
    private static final ChatFormatting ACCENT = ChatFormatting.LIGHT_PURPLE;

    public HeartOfSingularityItem(Properties properties) {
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

        int remaining = ArtifactCooldown.remaining(stack, now, SingularityStats.COOLDOWN_TICKS);
        if (remaining > 0) {
            ArtifactCooldown.restoreOverlay(player, this, remaining);
            deny(level, player, Component.translatable(MESSAGE + "cooldown", ArtifactCooldown.format(remaining)));
            return true;
        }

        SingularitySpawner.Result result = SingularitySpawner.trySpawn(level, player);
        if (!result.isSuccess()) {
            deny(level, player, Component.translatable(result.translationKey()));
            return true;
        }

        // Cooldown starts at activation and only after a successful spawn.
        ArtifactCooldown.start(player, this, stack, now, SingularityStats.COOLDOWN_TICKS);
        return true;
    }

    private static void deny(ServerLevel level, ServerPlayer player, MutableComponent message) {
        player.displayClientMessage(message.withStyle(ChatFormatting.RED), true);
        AnchorEffects.playDenied(level, player.position());
    }

    @Override
    public int cooldownTicks() {
        return SingularityStats.COOLDOWN_TICKS;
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
        ArtifactTooltip.description(tooltip, "heart_of_singularity.description");
        ArtifactTooltip.effect(tooltip, ACCENT, "heart_of_singularity.effect.1", "heart_of_singularity.effect.2");

        ArtifactTooltip.blank(tooltip);
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.RADIUS, "stat.radius", ArtifactTooltip.blocks(SingularityStats.RADIUS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.RADIUS, "stat.wave_radius", ArtifactTooltip.blocks(SingularityStats.WAVE_RADIUS));
        ArtifactTooltip.stat(tooltip, ACCENT, TooltipIcon.DURATION, "stat.duration",
                ArtifactTooltip.seconds(SingularityStats.CHARGE_TICKS + SingularityStats.ACTIVE_TICKS));
        ArtifactTooltip.cooldownStat(tooltip, ACCENT, stack, SingularityStats.COOLDOWN_TICKS);

        ArtifactTooltip.upgrades(tooltip, ACCENT, stack);
        ArtifactTooltip.recharging(tooltip, stack, SingularityStats.COOLDOWN_TICKS);
    }
}